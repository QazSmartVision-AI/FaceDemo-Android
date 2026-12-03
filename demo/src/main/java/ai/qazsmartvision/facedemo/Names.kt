package ai.qazsmartvision.facedemo

import java.security.SecureRandom
import java.util.Locale

/** Random display names for new enrollments, such as "Aruzhan 47". */
internal object Names {
    private val FIRST = arrayOf(
        "Aruzhan", "Alikhan", "Aigerim", "Nursultan", "Dana", "Timur", "Madina", "Yerlan",
        "Asel", "Daniyar", "Kamila", "Arman", "Zarina", "Bekzat", "Aliya", "Sanzhar",
        "Alex", "Maria", "David", "Emma", "Lucas", "Sofia", "Leo", "Mia",
    )
    private val RANDOM = SecureRandom()

    /**
     * Returns a random name that is not in taken (compared case-insensitively), so saving it
     * creates a new person instead of adding a photo to an existing one.
     */
    fun random(taken: Collection<String>): String {
        while (true) {
            val name = String.format(Locale.US, "%s %d",
                FIRST[RANDOM.nextInt(FIRST.size)], 10 + RANDOM.nextInt(90))
            if (taken.none { it.equals(name, ignoreCase = true) }) return name
        }
    }
}
