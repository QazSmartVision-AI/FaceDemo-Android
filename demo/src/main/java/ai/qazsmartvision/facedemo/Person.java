package ai.qazsmartvision.facedemo;

import java.io.File;

/** An enrolled person. Immutable snapshot; FaceStore returns fresh copies after changes. */
final class Person {
    final String id;
    final String name;
    final long enrolledAt;
    final int photoCount;
    final File thumbnail;

    Person(String id, String name, long enrolledAt, int photoCount, File thumbnail) {
        this.id = id;
        this.name = name;
        this.enrolledAt = enrolledAt;
        this.photoCount = photoCount;
        this.thumbnail = thumbnail;
    }
}
