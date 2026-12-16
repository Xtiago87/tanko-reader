package dev.tiago.tankoreader.domain.model

/** Reading direction. Default is left to right; never inferred from the folder name (AGENTS.md §4.8). */
enum class ReadingDirection { LTR, RTL }

/** Paged (one page per screen) or continuous vertical scroll (webtoon). */
enum class ReadingMode { PAGED, VERTICAL }

/** How a page fits the screen: whole page (default), fill width, or fill height (AGENTS.md §5). */
enum class FitMode { PAGE, WIDTH, HEIGHT }
