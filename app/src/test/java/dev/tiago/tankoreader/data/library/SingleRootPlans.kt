package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder

// What the scanner does with a library of one root, in one call, for the plan tests.

fun IndexPlanner.filesToRead(
    found: List<ClassifiedFolder>,
    existingFolders: List<Folder>,
    existingDocuments: List<Document>,
): List<FileToRead> = RenameMatcher(series(1, found), existingFolders, existingDocuments).filesToRead()

fun IndexPlanner.plan(
    rootId: Long,
    found: List<ClassifiedFolder>,
    existingFolders: List<Folder>,
    existingDocuments: List<Document>,
    firstScan: Boolean,
    now: Long,
    fingerprints: Map<String, String?> = emptyMap(),
): IndexPlan = plan(
    rootId, found, existingFolders, existingDocuments, firstScan, now, fingerprints,
    kept = RenameMatcher(series(rootId, found), existingFolders, existingDocuments).match(fingerprints),
)
