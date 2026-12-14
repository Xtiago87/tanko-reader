package dev.tiago.tankoreader.data.db.entity

/** Reading direction. Default is left to right; never inferred from the folder name. */
enum class ReadingDirection { LTR, RTL }

/** Paged (one page per screen) or continuous vertical scroll (webtoon). */
enum class ReadingMode { PAGED, VERTICAL }

/** How a page fits the screen: whole page (default), fill width, or fill height. */
enum class FitMode { PAGE, WIDTH, HEIGHT }

/** A folder with subfolders groups series; a folder with PDFs is a series read in order. */
enum class FolderKind { GROUP, SERIES }
