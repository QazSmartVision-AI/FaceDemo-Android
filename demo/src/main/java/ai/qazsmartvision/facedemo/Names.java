package ai.qazsmartvision.facedemo;

import java.security.SecureRandom;
import java.util.Collection;
import java.util.Locale;
import java.util.Random;

/** Random display names for new enrollments, such as "Aruzhan 47". */
final class Names {
    private static final String[] FIRST = {
            "Aruzhan", "Alikhan", "Aigerim", "Nursultan", "Dana", "Timur", "Madina", "Yerlan",
            "Asel", "Daniyar", "Kamila", "Arman", "Zarina", "Bekzat", "Aliya", "Sanzhar",
            "Alex", "Maria", "David", "Emma", "Lucas", "Sofia", "Leo", "Mia",
    };
    private static final Random RANDOM = new SecureRandom();

    private Names() {}

    /**
     * Returns a random name that is not in taken (compared case-insensitively), so saving it
     * creates a new person instead of adding a photo to an existing one.
     */
    static String random(Collection<String> taken) {
        while (true) {
            String name = String.format(Locale.US, "%s %d",
                    FIRST[RANDOM.nextInt(FIRST.length)], 10 + RANDOM.nextInt(90));
            boolean used = false;
            for (String existing : taken) {
                if (existing.equalsIgnoreCase(name)) {
                    used = true;
                    break;
                }
            }
            if (!used) return name;
        }
    }
}
