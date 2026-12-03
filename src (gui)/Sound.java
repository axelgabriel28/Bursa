import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;

/** Original retro sound effects, computed from a few notes each, so there are no audio files. */
enum Sound {
    /** A wooden tap for moving between places. */
    STEP(tone(0, 50, 64, 55, 0.5), noise(0, 14, 110, 0.2)),
    /** The farm wakes up: a rising tune that lands on a chord. */
    START(thin(0, 110, 60, 60, 0.3), thin(95, 110, 64, 64, 0.3), thin(190, 110, 67, 67, 0.3), thin(285, 110, 72, 72, 0.3),
            thin(380, 110, 69, 69, 0.3), tone(475, 520, 72, 72, 0.3), thin(475, 520, 76, 76, 0.22), tone(475, 520, 79, 79, 0.25)),
    /** A seed thuds into the soil, then a sprout pops out. */
    PLANT(tone(0, 90, 45, 36, 0.8), noise(0, 60, 80, 0.35), tone(130, 140, 58, 75, 0.5), thin(265, 70, 82, 84, 0.25)),
    /** Coins tumble into the pouch and ring. */
    INCOME(thin(0, 70, 81, 81, 0.3), thin(55, 70, 86, 86, 0.3), thin(110, 70, 83, 83, 0.3), thin(165, 260, 90, 90, 0.28),
            tone(165, 260, 78, 78, 0.3)),
    /** Coins slip out on a falling line. */
    EXPENSE(square(0, 70, 76, 74, 0.25), square(75, 70, 71, 69, 0.25), square(150, 150, 64, 57, 0.25), noise(150, 110, 100, 0.15)),
    /** The cart rattles off, then the doorbell rings. */
    COURIER(noise(0, 45, 88, 0.4), tone(0, 45, 48, 45, 0.5), noise(95, 45, 91, 0.4), tone(95, 45, 50, 47, 0.5),
            noise(175, 40, 94, 0.4), tone(175, 40, 52, 49, 0.5), noise(240, 35, 97, 0.4), tone(330, 150, 79, 79, 0.5),
            tone(450, 280, 75, 75, 0.5)),
    /** Three crunchy bites and a happy hum. */
    RATION(noise(0, 60, 100, 0.5), noise(90, 55, 96, 0.5), noise(175, 50, 92, 0.45), tone(260, 110, 55, 57, 0.6), tone(370, 160, 57, 62, 0.6)),
    /** A note is pinned to the board, with a call to adventure. */
    QUEST(noise(0, 25, 105, 0.5), square(60, 60, 67, 67, 0.22), square(130, 60, 67, 67, 0.22), square(200, 240, 74, 74, 0.25),
            tone(200, 240, 62, 62, 0.35)),
    /** A savings goal is reached. */
    TRIUMPH(square(0, 100, 67, 67, 0.2), square(110, 100, 72, 72, 0.2), square(220, 100, 76, 76, 0.2), square(330, 190, 79, 79, 0.22),
            square(540, 90, 76, 76, 0.2), square(640, 620, 84, 84, 0.2), tone(640, 620, 72, 72, 0.3), thin(640, 620, 79, 79, 0.15),
            tone(330, 190, 60, 60, 0.3), thin(760, 120, 96, 96, 0.1), thin(880, 120, 100, 100, 0.1)),
    /** Two papers change places. */
    SHUFFLE(noise(0, 70, 104, 0.3), noise(95, 80, 112, 0.3), tone(0, 70, 60, 65, 0.3), tone(95, 80, 65, 60, 0.3)),
    /** A turnip is pulled until it pops out of the ground. */
    UPROOT(tone(0, 190, 41, 60, 0.5), noise(60, 130, 84, 0.2), tone(200, 60, 76, 88, 0.6), noise(200, 18, 115, 0.3)),
    /** A brush paints a new name on the sign. */
    SCRIBBLE(noise(0, 60, 108, 0.25), noise(80, 45, 112, 0.25), noise(145, 90, 106, 0.25), thin(260, 130, 79, 81, 0.25)),
    /** Two bolts slide shut. */
    LOCK(noise(0, 25, 98, 0.5), tone(0, 60, 57, 52, 0.6), noise(120, 30, 90, 0.5), tone(120, 140, 45, 40, 0.8)),
    /** The bolts slide back and the door creaks. */
    UNLOCK(tone(0, 70, 40, 45, 0.8), noise(0, 25, 90, 0.5), tone(110, 60, 52, 57, 0.6), square(190, 200, 50, 62, 0.14)),
    /** An old printer, then the paper tears off. */
    PRINT(square(0, 22, 86, 86, 0.2), square(45, 22, 84, 84, 0.2), square(90, 22, 86, 86, 0.2), square(135, 22, 84, 84, 0.2),
            square(180, 22, 86, 86, 0.2), square(225, 22, 84, 84, 0.2), square(270, 22, 88, 88, 0.2), noise(340, 170, 102, 0.35)),
    /** A bump on the head: that did not work. */
    BONK(square(0, 80, 48, 43, 0.3), tone(0, 80, 48, 43, 0.4), square(110, 150, 43, 36, 0.3), tone(110, 150, 43, 36, 0.4)),
    /** Sprout tilts its head. */
    ASK(tone(0, 70, 67, 67, 0.5), tone(85, 150, 69, 76, 0.5)),
    /** A lullaby. */
    REST(tone(0, 260, 76, 76, 0.5), tone(220, 260, 72, 72, 0.5), tone(440, 260, 74, 74, 0.5), tone(660, 560, 67, 67, 0.5),
            tone(660, 560, 60, 60, 0.35)),
    /** Sprout's voice. */
    TALK_LOW(tone(0, 55, 69, 67, 0.22)), TALK_MID(tone(0, 55, 72, 74, 0.22)), TALK_HIGH(tone(0, 55, 76, 77, 0.22));

    static final int RATE = 22050;
    private static final double MASTER = 0.45;
    private static final ExecutorService SPEAKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "bursa-sound");
        thread.setDaemon(true);
        return thread;
    });

    private enum Wave { TONE, SQUARE, THIN, NOISE }

    /** Times are in milliseconds. Pitches are MIDI note numbers, and a note slides from one to the other. */
    private record Note(Wave wave, int at, int length, double from, double to, double volume) { }

    private final Note[] notes;
    private Clip clip; // Used only by the speaker thread.

    Sound(Note... notes) { this.notes = notes; }

    private static Note tone(int at, int length, double from, double to, double volume) { return new Note(Wave.TONE, at, length, from, to, volume); }
    private static Note square(int at, int length, double from, double to, double volume) { return new Note(Wave.SQUARE, at, length, from, to, volume); }
    private static Note thin(int at, int length, double from, double to, double volume) { return new Note(Wave.THIN, at, length, from, to, volume); }
    private static Note noise(int at, int length, double pitch, double volume) { return new Note(Wave.NOISE, at, length, pitch, pitch, volume); }

    /** The same letter always gets the same pitch, so every sentence has its own melody. */
    static Sound talk(char letter) {
        return switch (letter % 3) {
            case 0 -> TALK_LOW;
            case 1 -> TALK_MID;
            default -> TALK_HIGH;
        };
    }

    short[] samples() {
        int end = 0;
        for (Note note : notes) end = Math.max(end, note.at + note.length);
        double[] mix = new double[end * RATE / 1000];
        Random random = new Random(7); // Fixed seed: a sound is the same every time.
        for (Note note : notes) {
            int start = note.at * RATE / 1000;
            int length = note.length * RATE / 1000;
            double phase = 0;
            double grain = 0;
            for (int i = 0; i < length && start + i < mix.length; i++) {
                double progress = (double) i / length;
                double step = 440 * Math.pow(2, (note.from + (note.to - note.from) * progress - 69) / 12) / RATE;
                if (note.wave == Wave.NOISE && (i == 0 || phase + step >= 1)) grain = random.nextDouble() * 2 - 1;
                phase = (phase + step) % 1;
                double value = switch (note.wave) {
                    case TONE -> 1 - 4 * Math.abs((phase + 0.25) % 1 - 0.5);
                    case SQUARE -> phase < 0.5 ? 1 : -1;
                    case THIN -> phase < 0.2 ? 1 : -0.25;
                    case NOISE -> grain;
                };
                double fadeIn = Math.min(1, i / (0.003 * RATE)); // Without it, every note would start with a click.
                mix[start + i] += value * note.volume * fadeIn * Math.pow(1 - progress, 1.4);
            }
        }
        short[] samples = new short[mix.length];
        for (int i = 0; i < mix.length; i++) {
            samples[i] = (short) (Math.max(-1, Math.min(1, mix[i] * MASTER)) * Short.MAX_VALUE);
        }
        return samples;
    }

    /** Starts the audio device early. On Windows the first sound would otherwise come about a second late. */
    static void wake() { SPEAKER.execute(() -> start(open(new short[RATE / 10]))); }

    /** Returns at once. On a computer without speakers it does nothing. */
    void play() {
        SPEAKER.execute(() -> {
            if (clip == null) clip = open(samples());
            start(clip);
        });
    }

    private static void start(Clip clip) {
        if (clip == null) return;
        clip.stop();
        clip.flush(); // Without it, replaying a clip that has just ended is sometimes silent.
        clip.setFramePosition(0);
        clip.start();
    }

    /** Null when there is no usable sound device. Every sound also has a text, so nothing is lost. */
    private static Clip open(short[] samples) {
        byte[] bytes = new byte[samples.length * 2];
        for (int i = 0; i < samples.length; i++) {
            bytes[2 * i] = (byte) samples[i];
            bytes[2 * i + 1] = (byte) (samples[i] >> 8);
        }
        try {
            Clip clip = AudioSystem.getClip();
            clip.open(new AudioFormat(RATE, 16, 1, true, false), bytes, 0, bytes.length);
            return clip;
        } catch (LineUnavailableException | IllegalArgumentException e) {
            return null;
        }
    }
}
