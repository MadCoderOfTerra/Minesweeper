import javax.sound.sampled.*;
import java.io.File;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

public class AudioEngine {
    private static final String[] ALT = {
            "bgm", "gameover", "win"
    };
    private static final String[] SFX = {
            "click", "flood", "flag", "boom", "undo"
    };

    private final Map<String, Clip> altTracks = new HashMap<>();
    private final Map<String, Clip> sfxClips = new HashMap<>();
    private boolean enabled = true;
    private boolean gameplayActive = false;
    private String activeEndTrack = null;

    public AudioEngine() {
        this("altsounds", "sounds");
    }

    public AudioEngine(String altFolderName, String sfxFolderName) {
        File altDir = locateDirectory(altFolderName);
        if (altDir != null) {
            for (String name : ALT) {
                loadClip(altTracks, name, new File(altDir, name + ".wav"));
            }
        }

        File sfxDir = locateDirectory(sfxFolderName);
        if (sfxDir != null) {
            for (String name : SFX) {
                loadClip(sfxClips, name, new File(sfxDir, name + ".wav"));
            }
        }
    }

    private File locateDirectory(String folderName) {
        try {
            URI uri = AudioEngine.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI();
            File codeLocation = new File(uri);
            File dir = codeLocation.isDirectory() ? codeLocation : codeLocation.getParentFile();
            for (int i = 0; i <= 6 && dir != null; i++) {
                File candidate = new File(dir, folderName);
                if (candidate.isDirectory()) {
                    return candidate;
                }
                dir = dir.getParentFile();
            }
        } catch (Exception ignored) {
        }
        File fallback = new File(folderName);
        return fallback.isDirectory() ? fallback : null;
    }

    private void loadClip(Map<String, Clip> targetMap, String name, File file) {
        if (!file.isFile()) {
            return;
        }
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(file)) {
            Clip clip = AudioSystem.getClip();
            clip.open(stream);
            targetMap.put(name, clip);
        } catch (Exception ignored) {
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            stopAll();
        } else if (gameplayActive) {
            startBgm();
        }
    }

    public void setGameplayActive(boolean active) {
        this.gameplayActive = active;
        if (!active) {
            stopBgm();
        } else if (enabled) {
            startBgm();
        }
    }

    public void startBgm() {
        if (!enabled || !gameplayActive) {
            return;
        }
        Clip bgm = altTracks.get("bgm");
        if (bgm == null) {
            return;
        }
        try {
            if (!bgm.isRunning()) {
                bgm.setFramePosition(0);
                bgm.loop(Clip.LOOP_CONTINUOUSLY);
            }
        } catch (Exception ignored) {
        }
    }

    public void stopBgm() {
        Clip bgm = altTracks.get("bgm");
        if (bgm == null) {
            return;
        }
        try {
            if (bgm.isRunning()) {
                bgm.stop();
            }
            bgm.setFramePosition(0);
        } catch (Exception ignored) {
        }
    }

    public void stopEndTrack() {
        if (activeEndTrack == null) {
            return;
        }
        Clip clip = altTracks.get(activeEndTrack);
        if (clip != null) {
            try {
                if (clip.isRunning()) {
                    clip.stop();
                }
                clip.setFramePosition(0);
            } catch (Exception ignored) {
            }
        }
        activeEndTrack = null;
    }

    public void playEndTrack(String name) {
        stopBgm();
        stopEndTrack();
        if (!enabled) {
            return;
        }
        Clip clip = altTracks.get(name);
        if (clip == null) {
            return;
        }
        try {
            activeEndTrack = name;
            clip.setFramePosition(0);
            clip.start();
        } catch (Exception ignored) {
        }
    }

    public void playSfx(String name) {
        if (!enabled) {
            return;
        }
        Clip clip = sfxClips.get(name);
        if (clip == null) {
            return;
        }
        try {
            if (clip.isRunning()) {
                clip.stop();
            }
            clip.setFramePosition(0);
            clip.start();
        } catch (Exception ignored) {
        }
    }

    public void stopSfx() {
        for (Clip clip : sfxClips.values()) {
            try {
                if (clip.isRunning()) {
                    clip.stop();
                }
                clip.setFramePosition(0);
            } catch (Exception ignored) {
            }
        }
    }

    public void stopAll() {
        gameplayActive = false;
        stopBgm();
        stopEndTrack();
        stopSfx();
    }

    public void closeAll() {
        stopAll();
        closeMap(altTracks);
        closeMap(sfxClips);
    }

    private void closeMap(Map<String, Clip> map) {
        for (Clip clip : map.values()) {
            try {
                clip.close();
            } catch (Exception ignored) {
            }
        }
        map.clear();
    }
}