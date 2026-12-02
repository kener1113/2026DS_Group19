package tw.edu.nccu.memedetective.image;

/**
 * 圖片的文字證據欄位與在 K 中的係數。
 * K = (3·TITLE + 2·ALT + 2·CAPTION + 1·NEARBY + 1·FILENAME) / 9（Proposal 3.5 的 3T+2A+2C+N 再加上檔名）。
 * DESCRIPTION（Tavily 依圖片內容產生的描述）不屬於網頁文字，單獨算成 V。
 */
public enum EvidenceField {
    TITLE("來源頁標題", 3),
    ALT("alt", 2),
    CAPTION("caption", 2),
    NEARBY("附近文字", 1),
    FILENAME("檔名", 1),
    DESCRIPTION("Tavily 圖片描述", 0);

    private final String label;
    private final int kWeight;

    EvidenceField(String label, int kWeight) {
        this.label = label;
        this.kWeight = kWeight;
    }

    public String label() { return label; }

    public int kWeight() { return kWeight; }

    public static int kWeightSum() {
        int s = 0;
        for (EvidenceField f : values()) s += f.kWeight;
        return s;
    }
}
