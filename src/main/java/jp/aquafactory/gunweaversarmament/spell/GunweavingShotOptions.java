package jp.aquafactory.gunweaversarmament.spell;

/** 発射ごとに確定する共通設定。追撃は詠唱時と異なる設定も使用できる。 */
public record GunweavingShotOptions(boolean freeAmmo, FireDelay delay, float damage, float recoil,
                                   double fireRate, boolean continuous) {
    public enum FireDelay { RESPECT, IGNORE }

    public static GunweavingShotOptions standard(FireDelay delay) {
        return new GunweavingShotOptions(false, delay, 1, 1, 1, false);
    }

    public GunweavingShotOptions free() {
        return new GunweavingShotOptions(true, delay, damage, recoil, fireRate, continuous);
    }

    public GunweavingShotOptions withDamageAndRecoil(float damage, float recoil) {
        return new GunweavingShotOptions(freeAmmo, delay, damage, recoil, fireRate, continuous);
    }

    public GunweavingShotOptions continuous(double rate) {
        return new GunweavingShotOptions(freeAmmo, delay, damage, recoil, rate, true);
    }
}
