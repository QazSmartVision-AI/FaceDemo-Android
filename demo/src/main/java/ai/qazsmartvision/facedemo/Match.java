package ai.qazsmartvision.facedemo;

/** One search result: an enrolled person and their best FaceTemplate.verify score. */
final class Match {
    final String id;
    final float score;

    Match(String id, float score) {
        this.id = id;
        this.score = score;
    }
}
