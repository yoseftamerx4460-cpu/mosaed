package eg.mosaed.agent;

/** The fixed budget for what one screen may cost the model. */
public final class ScreenBudget {

    public static final int MAX_NODES = 60;
    public static final int MAX_CHARS = 3500;

    private ScreenBudget() {}

    /** Would this line still fit? Called before a line is added to the screen text. */
    public static boolean fits(int nodesSoFar, int charsSoFar, int nextLineLength) {
        if (nodesSoFar >= MAX_NODES) return false;
        return charsSoFar + nextLineLength <= MAX_CHARS;
    }
}
