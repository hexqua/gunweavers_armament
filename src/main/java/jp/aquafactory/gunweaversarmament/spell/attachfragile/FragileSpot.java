package jp.aquafactory.gunweaversarmament.spell.attachfragile;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public record FragileSpot(Vec3 offset, long start, long end, float multiplier) {
    private static final double RADIUS = 0.45;

    // IA の移動補正で広がった当たり判定から、本来の表面まで弾道を延長する。
    static Vec3 contact(LivingEntity target, Vec3 impact, Vec3 velocity) {
        var box = target.getBoundingBox();
        var direction = velocity.normalize();
        double reach = impact.distanceTo(box.getCenter()) + box.getSize() * 3 + 1;
        return box.clip(impact.subtract(direction.scale(0.001)), impact.add(direction.scale(reach)))
                .orElseGet(() -> new Vec3(Mth.clamp(impact.x, box.minX, box.maxX),
                        Mth.clamp(impact.y, box.minY, box.maxY), Mth.clamp(impact.z, box.minZ, box.maxZ)));
    }

    static Vec3 local(LivingEntity target, Vec3 point) {
        Vec3 relative = point.subtract(target.position()).yRot(target.yBodyRot * Mth.DEG_TO_RAD);
        return new Vec3(relative.x, relative.y / Math.max(0.001, target.getBbHeight()), relative.z);
    }

    public static Vec3 position(Vec3 offset, Vec3 origin, float height, float yaw) {
        return origin.add(offset.multiply(1, height, 1).yRot(-yaw * Mth.DEG_TO_RAD));
    }

    boolean matches(LivingEntity target, Vec3 point) {
        return position(offset, target.position(), target.getBbHeight(), target.yBodyRot)
                .distanceToSqr(point) <= RADIUS * RADIUS;
    }
}
