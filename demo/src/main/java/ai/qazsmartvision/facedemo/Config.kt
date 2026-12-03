package ai.qazsmartvision.facedemo

/** Decision thresholds. The SDK returns scores only; the app decides. */
internal object Config {
    /** Live when LivenessResult.score >= this. */
    const val LIVENESS_THRESHOLD = 0.76f
    /** Same person when the FaceTemplate.verify score >= this. */
    const val MATCH_THRESHOLD = 0.80f
    /** Number of candidates shown on the identify screen. */
    const val TOP_MATCHES = 3
    /** Images are downscaled to this longest edge before analysis. */
    const val MAX_IMAGE_EDGE = 1600
}
