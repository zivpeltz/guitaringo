package io.github.zivpeltz.guitaringo.domain

data class AchievementDef(val id: String, val emoji: String, val title: String, val description: String)

data class AchievementStats(
    val lessonsCompleted: Int,
    val perfectLessons: Int,
    val longestStreak: Int,
    val bestChangesPerMinute: Int,
    val totalXp: Int,
    val practiceSeconds: Int,
    val completedUnits: Set<String>,
    /** Unit ids of each grade. */
    val unitsByGrade: Map<Int, Set<String>>,
    val songsCompleted: Int = 0,
    /** Best percent on the beat in a strum-along or song, if any were scored. */
    val bestRhythmPercent: Int = 0,
    /** Grades whose exam was passed (not skipped). Null = don't check (older callers). */
    val examsPassed: Set<Int>? = null,
)

object Achievements {
    val all = listOf(
        AchievementDef("first_lesson", "🎸", "First steps", "Finish your first lesson"),
        AchievementDef("lessons_10", "📚", "Bookworm", "Finish 10 lessons"),
        AchievementDef("perfect", "💯", "Flawless", "Finish a lesson with no mistakes"),
        AchievementDef("streak_3", "🔥", "Warming up", "Reach a 3-day streak"),
        AchievementDef("streak_7", "🔥", "One week strong", "Reach a 7-day streak"),
        AchievementDef("streak_30", "🌋", "Unstoppable", "Reach a 30-day streak"),
        AchievementDef("streak_100", "☄️", "Legend", "Reach a 100-day streak"),
        AchievementDef("changes_20", "⚡", "Quick hands", "20 changes in a minute"),
        AchievementDef("changes_30", "⚡", "Grade 1 speed", "30 changes in a minute"),
        AchievementDef("changes_60", "🚀", "Lightning", "60 changes in a minute"),
        AchievementDef("xp_100", "⭐", "Getting going", "Earn 100 XP"),
        AchievementDef("xp_1000", "🌟", "Dedicated", "Earn 1,000 XP"),
        AchievementDef("practice_1h", "⏱️", "First hour", "Practise for an hour in total"),
        AchievementDef("practice_10h", "🕰️", "Ten hours in", "Practise for 10 hours in total"),
        AchievementDef("all_8_chords", "✋", "All eight", "Finish the G chord unit"),
        AchievementDef("grade_1", "🎓", "Grade 1 graduate", "Finish every Grade 1 unit"),
        AchievementDef("grade_2", "🎓", "Grade 2 graduate", "Finish every Grade 2 unit"),
        AchievementDef("grade_3", "🏅", "Beginner no more", "Finish every Grade 3 unit"),
        AchievementDef("first_song", "🎵", "Encore", "Play a whole song from start to finish"),
        AchievementDef("on_the_beat", "🥁", "On the beat", "Score 90% or more in a strum-along or song"),
    )
    private val byId = all.associateBy { it.id }

    fun def(id: String): AchievementDef? = byId[id]

    fun earned(s: AchievementStats): Set<String> = buildSet {
        if (s.lessonsCompleted >= 1) add("first_lesson")
        if (s.lessonsCompleted >= 10) add("lessons_10")
        if (s.perfectLessons >= 1) add("perfect")
        for (n in listOf(3, 7, 30, 100)) if (s.longestStreak >= n) add("streak_$n")
        for (n in listOf(20, 30, 60)) if (s.bestChangesPerMinute >= n) add("changes_$n")
        if (s.totalXp >= 100) add("xp_100")
        if (s.totalXp >= 1000) add("xp_1000")
        if (s.practiceSeconds >= 3600) add("practice_1h")
        if (s.practiceSeconds >= 36000) add("practice_10h")
        if ("g1u6" in s.completedUnits) add("all_8_chords")
        for ((grade, units) in s.unitsByGrade) {
            val examOk = s.examsPassed?.contains(grade) ?: true
            if (grade in 1..3 && units.isNotEmpty() && s.completedUnits.containsAll(units) && examOk) add("grade_$grade")
        }
        if (s.songsCompleted >= 1) add("first_song")
        if (s.bestRhythmPercent >= 90) add("on_the_beat")
    }
}
