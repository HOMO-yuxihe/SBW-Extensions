package yuxihe.extensiontest.mixin;

import com.atsuishio.superbwarfare.entity.projectile.SmokeDecoyEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yuxihe.extensiontest.skill.ISecondSkillVehicle;
import yuxihe.extensiontest.skill.SecondSkillConstants;

/**
 * 载具端核心：模拟 SBW 的 hasDecoy()/releaseDecoy() 链路，把第二技能接进
 * processInput -> baseTick 的调用链。
 *
 * <p>调用链（与 SBW 诱饵机制完全同构）：</p>
 * <pre>
 * 客户端 KeyMapping(G)
 *   -> ClientEventHandlerMixin 把第 9 位写入 keys
 *   -> SBW 自带 VehicleMovementMessage 发往服务端（驾驶员校验也在其中）
 *   -> VehicleEntity.processInput(keys)  [本类 @Inject 解析 bit]
 *   -> VehicleEntity.baseTick()          [本类 @Inject：上升沿 + 冷却 + 执行]
 *   -> 修理 / 主动防御烟幕
 *   -> 同步 EntityData 冷却给客户端 HUD
 * </pre>
 */
@Mixin(VehicleEntity.class)
public abstract class VehicleEntityMixin implements ISecondSkillVehicle {

    /** 冷却的同步数据；SBW 用同样方式同步 DecoyReady，这里照做。 */
    @Unique
    private static final EntityDataAccessor<Integer> DATA_SECOND_SKILL_CD =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);

    /** 按键下降/上升沿检测用的上一帧状态，仅服务端使用。 */
    @Unique
    private boolean extensiontest$secondSkillInput = false;

    @Unique
    private boolean extensiontest$secondSkillPrevInput = false;

    /** 持续修理的剩余 tick，仅服务端使用；由 repair 技能初始化，与技能冷却解耦。 */
    @Unique
    private int extensiontest$repairRemaining = 0;

    @Unique
    private boolean extensiontest$disableNaturalRepair = false;

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void extensiontest$defineSyncedData(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        self.getEntityData().define(DATA_SECOND_SKILL_CD, 0);
    }

    // 使用修理技能后修理时长内每刻触发；满血时跳过，避免无谓的同步
    @Unique
    private void extensiontest$repairTick(VehicleEntity vehicle) {
        //检查载具的呼吸回血冷却以检测是否受到伤害
        int cd=vehicle.getRepairCoolDown();
        if(cd != 0) {
            //受伤打断修理
            extensiontest$repairRemaining = 0;
        }

        //禁用呼吸回血则还原原设置
        if(extensiontest$disableNaturalRepair && extensiontest$repairRemaining == 0) {
            vehicle.setRepairCoolDown(-1);
        }

        float current = vehicle.getHealth();
        float max = vehicle.getMaxHealth();
        if (current >= max) {
            return;
        }

        //使用原生治愈函数，避免负数血量导致BUG
        vehicle.heal(SecondSkillConstants.REPAIR_AMOUNT);
    }

    // ---------------------------------------------------------------------
    // 1) 解析 keys 位：等价于 SBW processInput 里 setDecoyInputDown(...)
    // ---------------------------------------------------------------------
    @Inject(method = "processInput", at = @At("TAIL"), remap = false)
    private void extensiontest$onProcessInput(short keys, CallbackInfo ci) {
        boolean down = (keys & SecondSkillConstants.SECOND_SKILL_BIT) != 0;
        this.extensiontest$setSecondSkillInput(down);
    }

    // ---------------------------------------------------------------------
    // 2) tick 中处理：上升沿 + 冷却 + 执行，等价于 hasDecoy()/releaseDecoy() 分支
    // ---------------------------------------------------------------------
    @Inject(method = "baseTick", at = @At("TAIL"))
    private void extensiontest$onBaseTick(CallbackInfo ci) {
        Entity selfEntity = (Entity) (Object) this;
        VehicleEntity self = (VehicleEntity) (Object) this;

        // 只在服务端执行技能（权威侧），客户端仍会更新冷却显示用的同步值。
        if (selfEntity.level().isClientSide) {
            return;
        }

        // 冷却递减
        int cooldown = this.extensiontest$getSecondSkillCooldown();
        if (cooldown > 0) {
            this.extensiontest$setSecondSkillCooldown(cooldown - 1);
        }

        // 持续修理：只由 repair 技能初始化，与冷却解耦，防御技能不会误触发回血
        if (this.extensiontest$repairRemaining > 0) {
            this.extensiontest$repairRemaining--;
            this.extensiontest$repairTick(self);
        }

        boolean down = this.extensiontest$getSecondSkillInput();
        boolean justPressed = down && !this.extensiontest$secondSkillPrevInput;
        this.extensiontest$secondSkillPrevInput = down;

        if (justPressed && this.extensiontest$getSecondSkillCooldown() <= 0) {
            this.extensiontest$executeSecondSkill(self);
            this.extensiontest$setSecondSkillCooldown(SecondSkillConstants.COOLDOWN_TICKS);
        }

        // 消费按键状态，避免长按连续触发（SBW releaseSmokeDecoy 会把 decoyInputDown 置回 false）
        if (down) {
            this.extensiontest$setSecondSkillInput(false);
        }
    }

    // ---------------------------------------------------------------------
    // 3) 技能执行体：按 NBT SecondSkillType 分派
    // ---------------------------------------------------------------------
    @Unique
    private void extensiontest$executeSecondSkill(VehicleEntity vehicle) {
        String type = vehicle.getPersistentData().getString(SecondSkillConstants.NBT_SKILL_TYPE);
        if (SecondSkillConstants.SKILL_DEFENSE.equalsIgnoreCase(type)) {
            this.extensiontest$repairRemaining = 0;
            extensiontest$activeDefense(vehicle);
        } else {
            extensiontest$repair(vehicle);
            this.extensiontest$repairRemaining = SecondSkillConstants.REPAIR_DURATION;
        }
    }

    /** 修理：直接回血，钳制到最大生命值。 */
    @Unique
    private void extensiontest$repair(VehicleEntity vehicle) {
        //呼吸回血冷却为-1说明该载具禁用了呼吸回血，同步状态以便后续还原
        //呼吸回血冷却为-1时载具正常状态下不会定义RepairAmount，此处不考虑该值对修理效率的影响
        if(vehicle.getRepairCoolDown() == -1) {
            extensiontest$disableNaturalRepair = true;
        }
        else {
            extensiontest$disableNaturalRepair = false;
        }

        //恢复车体血量
        //使用原生Heal函数
        vehicle.heal(SecondSkillConstants.FIRST_REPAIR_AMOUNT);

        //彻底修理所有模块
        vehicle.setTurretHealth(SecondSkillConstants.COMPONENT_MAX_HEALTH);
        vehicle.setMainEngineHealth(SecondSkillConstants.COMPONENT_MAX_HEALTH);
        vehicle.setSubEngineHealth(SecondSkillConstants.COMPONENT_MAX_HEALTH);
        vehicle.setLeftWheelHealth(SecondSkillConstants.COMPONENT_MAX_HEALTH);
        vehicle.setRightWheelHealth(SecondSkillConstants.COMPONENT_MAX_HEALTH);

        //触发呼吸回血
        vehicle.setRepairCoolDown(0);
    }

    /**
     * 主动防御：复用原模组的 {@link SmokeDecoyEntity}，生成一圈烟幕。
     * 这与 SBW 的 VehicleWeaponUtils.releaseSmokeDecoy 逻辑一致。
     */
    @Unique
    private void extensiontest$activeDefense(VehicleEntity vehicle) {
        if (!(vehicle.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 base = vehicle.getTurretVector(1.0F);
        for (int i = 0; i < 8; i++) {
            SmokeDecoyEntity smoke = new SmokeDecoyEntity(level);
            smoke.setPos(vehicle.getX(), vehicle.getY() + vehicle.getBbHeight(), vehicle.getZ());
            smoke.decoyShoot(vehicle, base.yRot((-78.75F + 22.5F * i) * Mth.DEG_TO_RAD), 4.0F, 8.0F);
            smoke.setDeltaMovement(smoke.getDeltaMovement().add(vehicle.getDeltaMovement()));
            level.addFreshEntity(smoke);
        }
    }

    // ---------------------------------------------------------------------
    // ISecondSkillVehicle 实现
    // ---------------------------------------------------------------------
    @Override
    public boolean extensiontest$getSecondSkillInput() {
        return this.extensiontest$secondSkillInput;
    }

    @Override
    public void extensiontest$setSecondSkillInput(boolean value) {
        this.extensiontest$secondSkillInput = value;
    }

    @Override
    public int extensiontest$getSecondSkillCooldown() {
        return ((Entity) (Object) this).getEntityData().get(DATA_SECOND_SKILL_CD);
    }

    @Override
    public void extensiontest$setSecondSkillCooldown(int ticks) {
        ((Entity) (Object) this).getEntityData().set(DATA_SECOND_SKILL_CD, ticks);
    }
}
