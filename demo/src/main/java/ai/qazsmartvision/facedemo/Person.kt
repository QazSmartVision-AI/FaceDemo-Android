package ai.qazsmartvision.facedemo

import java.io.File

/** An enrolled person. Immutable snapshot; FaceStore returns fresh copies after changes. */
internal data class Person(
    val id: String,
    val name: String,
    val enrolledAt: Long,
    val photoCount: Int,
    val thumbnail: File,
)
