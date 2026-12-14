package uz.fasllar;

public enum Season {
    QISH("Qish"), BAHOR("Bahor"), YOZ("Yoz"), KUZ("Kuz");

    public static volatile Season current = QISH;
    /** Shamol yo'nalishi (birlik vektor) va kuchi 0..1. */
    public static volatile float windX = 1, windZ = 0, windPower = 0.3f;

    public final String title;

    Season(String title) { this.title = title; }

    public static Season of(long dayTime, int days) {
        long day = Math.floorDiv(dayTime, 24000L);
        return values()[(int) Math.floorMod(Math.floorDiv(day, (long) days), 4L)];
    }
}
