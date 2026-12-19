package yuxihe.extensiontest.mixin;

import com.atsuishio.superbwarfare.client.overlay.DecoyOverlayHelper;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yuxihe.extensiontest.client.SecondSkillOverlayHelper;

/**
 * 把第二技能提示挂在 SBW 诱饵文字之后绘制。
 *
 * <p>为什么注入 DecoyOverlayHelper 而不是主 HUD 的 RETURN：
 * 诱饵文字是在各 HUD 内 {@code translate(p.x, p.y) + scale(0.75)} 之后用局部坐标画的，
 * 主 HUD 的 poseStack 已经 pop 回绝对坐标系，只能靠手动重建投影对齐，容易偏差。
 * 本 mixin 注入到诱饵渲染方法自身的 TAIL，此时 poseStack 仍停留在调用者设定的变换中，
 * 且方法的 x/y 参数就是诱饵文字的实际绘制坐标，直接 y + lineHeight 即可精确落在下一行，
 * 字号、横向对齐、缩放全部与 SBW 诱饵一致。</p>
 *
 * <p>帧内去重：renderThirdPersonDecoyInfo 在一帧内可能被准星 overlay 与主武器 HUD
 * 各调用一次。GuiGraphics 每帧新建、同帧所有 overlay 共享同一实例，
 * 因此用对象引用判定"同一帧已绘制过"，避免提示被画两遍。</p>
 *
 * <p>刻意不判断 entity.hasDecoy()：第二技能与诱饵是独立功能，
 * 没有诱饵的载具同样要显示第二技能提示。方法内部的 hasDecoy 判断
 * 只决定 SBW 自己画不画诱饵文字，不影响 TAIL 处本 mixin 的绘制。</p>
 */
@Mixin(DecoyOverlayHelper.class)
public abstract class DecoyOverlayHelperMixin {

    private static GuiGraphics extensiontest$lastFrameGraphics = null;

    @Inject(method = "renderThirdPersonDecoyInfo", at = @At("TAIL"), remap = false)
    private static void extensiontest$afterThirdPersonDecoy(
            VehicleEntity entity, GuiGraphics guiGraphics, int x, int y, int color,
            CallbackInfo ci) {
        if (guiGraphics == extensiontest$lastFrameGraphics) {
            return;
        }
        extensiontest$lastFrameGraphics = guiGraphics;

        int lineHeight = Minecraft.getInstance().font.lineHeight;
        SecondSkillOverlayHelper.renderThirdPerson(entity, guiGraphics, x, y + lineHeight, color);
    }

    @Inject(method = "renderFirstPersonDecoyInfo", at = @At("TAIL"), remap = false)
    private static void extensiontest$afterFirstPersonDecoy(
            VehicleEntity entity, GuiGraphics guiGraphics, int y, int color,
            CallbackInfo ci) {
        if (guiGraphics == extensiontest$lastFrameGraphics) {
            return;
        }
        extensiontest$lastFrameGraphics = guiGraphics;

        int lineHeight = Minecraft.getInstance().font.lineHeight;
        SecondSkillOverlayHelper.renderFirstPerson(entity, guiGraphics, y + lineHeight, color);
    }
}
