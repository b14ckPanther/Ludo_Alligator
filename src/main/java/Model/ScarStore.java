package Model;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Keeps the scars of the last hunt in a small file of their own in the data folder. */
public final class ScarStore {
    private final Path file;

    public ScarStore(Path file) {
        this.file = file;
    }

    /** The scars, or none if there was no hunt yet or the file is damaged: the game opens without them. */
    public List<Scar> load() {
        List<Scar> scars = new ArrayList<>();
        if (!Files.exists(file)) {
            return scars;
        }
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(in);
            for (PlayerColor color : PlayerColor.values()) {
                String hits = p.getProperty(color + ".hits");
                if (hits != null) {
                    scars.add(new Scar(p.getProperty(color + ".name"), color, Integer.parseInt(hits)));
                }
            }
            return scars;
        } catch (IOException | RuntimeException e) {
            return List.of();
        }
    }

    /** The new scars take the place of the old ones. */
    public void save(List<Scar> scars) {
        Properties p = new Properties();
        for (Scar scar : scars) {
            p.setProperty(scar.color() + ".name", scar.name());
            p.setProperty(scar.color() + ".hits", String.valueOf(scar.hits()));
        }
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                p.store(out, "What the alligator remembers of its last hunt");
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't save the scars", e);
        }
    }
}
