package ai.qazsmartvision.facedemo;

/** Decision thresholds. The SDK returns scores only; the app decides. */
final class Config {
    /** Live when LivenessResult.score >= this. */
    static final float LIVENESS_THRESHOLD = 0.76f;
    /** Same person when the FaceTemplate.verify score >= this. */
    static final float MATCH_THRESHOLD = 0.80f;
    /** Number of candidates shown on the identify screen. */
    static final int TOP_MATCHES = 3;
    /** Images are downscaled to this longest edge before analysis. */
    static final int MAX_IMAGE_EDGE = 1600;

    private Config() {}
}
