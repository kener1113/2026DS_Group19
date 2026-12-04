package tw.edu.nccu.memedetective.image;

import java.util.List;

/**
 * 重排後的一張圖片與完整分數拆解（Proposal 的 RankedResult）。
 * FinalScore = (P + λ·K + μ·V + M) × noisePenalty。
 */
public record RankedImage(ImageCandidate candidate, int baseRank, int newRank, double p, double k, double v,
                          double memeBoost, String memeReason, double noisePenalty, String noiseReason,
                          double finalScore, List<Evidence> evidence) {

    public RankedImage(ImageCandidate candidate, int baseRank, int newRank, double p, double k, double v,
                       double noisePenalty, String noiseReason, double finalScore, List<Evidence> evidence) {
        this(candidate, baseRank, newRank, p, k, v, 0, "", noisePenalty, noiseReason, finalScore, evidence);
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
}
