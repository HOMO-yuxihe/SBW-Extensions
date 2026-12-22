package yuxihe.extensiontest.util

import net.minecraft.world.entity.Entity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/**
 * 视线检查公共工具：从 [from] 到 [to] 做一次方块碰撞射线检测。
 *
 * <p>供雷达弹锁定/丢目标判定、载具主动防御拦截等场景共用。
 * Java 侧可直接通过 {@code LineOfSightUtil.hasLineOfSight(...)} 调用。</p>
 */
object LineOfSightUtil {

    /** 返回 from -> to 路径上第一个碰撞方块；无遮挡时 [HitResult.Type.MISS]。 */
    @JvmStatic
    @JvmOverloads
    fun firstBlockHit(
        level: Level,
        from: Vec3,
        to: Vec3,
        viewer: Entity? = null,
        includeFluid: Boolean = false
    ): BlockHitResult = level.clip(
        ClipContext(
            from,
            to,
            ClipContext.Block.COLLIDER,
            if (includeFluid) ClipContext.Fluid.ANY else ClipContext.Fluid.NONE,
            viewer
        )
    )

    /** 两个点之间是否无方块遮挡。 */
    @JvmStatic
    @JvmOverloads
    fun hasLineOfSight(level: Level, from: Vec3, to: Vec3, viewer: Entity? = null): Boolean =
        firstBlockHit(level, from, to, viewer).type == HitResult.Type.MISS

    /** 两个实体包围盒中心之间是否无方块遮挡。 */
    @JvmStatic
    fun hasLineOfSight(a: Entity, b: Entity): Boolean =
        hasLineOfSight(a.level(), a.boundingBox.center, b.boundingBox.center, a)
}
