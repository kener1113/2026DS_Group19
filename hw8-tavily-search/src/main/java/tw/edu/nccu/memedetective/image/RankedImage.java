package tw.edu.nccu.memedetective.image;

import java.util.List;

/**
 * 重排後的一張圖片與完整分數拆解（Proposal 的 RankedResult）。
 * FinalScore = (P + λ·K + μ·V + M + S) × noisePenalty × diversityDecay。
 * 其中 S（anchorBoost）為與重排第 1 名錨點圖的相似度雙向調整（相似加分、偏離扣分）。
 */
public record RankedImage(ImageCandidate candidate, int baseRank, int newRank, double p, double k, double v,
                          double memeBoost, String memeReason, double noisePenalty, String noiseReason,
                          double diversityDecay, double finalScore, List<Evidence> evidence,
                          double anchorBoost, double anchorSimilarity) {

    public RankedImage(ImageCandidate candidate, int baseRank, int newRank, double p, double k, double v,
                       double memeBoost, String memeReason, double noisePenalty, String noiseReason,
                       double diversityDecay, double finalScore, List<Evidence> evidence) {
        this(candidate, baseRank, newRank, p, k, v, memeBoost, memeReason, noisePenalty, noiseReason,
                diversityDecay, finalScore, evidence, 0.0, 0.0);
    }

    public RankedImage(ImageCandidate candidate, int baseRank, int newRank, double p, double k, double v,
                       double memeBoost, String memeReason, double noisePenalty, String noiseReason,
                       double finalScore, List<Evidence> evidence) {
        this(candidate, baseRank, newRank, p, k, v, memeBoost, memeReason, noisePenalty, noiseReason,
                1.0, finalScore, evidence, 0.0, 0.0);
    }

    public RankedImage(ImageCandidate candidate, int baseRank, int newRank, double p, double k, double v,
                       double noisePenalty, String noiseReason, double finalScore, List<Evidence> evidence) {
        this(candidate, baseRank, newRank, p, k, v, 0, "", noisePenalty, noiseReason,
                1.0, finalScore, evidence, 0.0, 0.0);
    }

    public int rankChange() {
        return baseRank - newRank;
    }

    public boolean isNoise() {
        return noisePenalty < 1.0;
    }

    public boolean hasMemeBoost() {
        return memeBoost > 0;
    }

    public boolean hasDiversityDecay() {
        return diversityDecay < 1.0;
    }

    public boolean hasAnchorBoost() {
        return anchorBoost > 0;
    }

    public boolean hasAnchorPenalty() {
        return anchorBoost < 0;
    }

    public boolean hasAnchorAdjustment() {
        return anchorBoost != 0.0;
    }
}
