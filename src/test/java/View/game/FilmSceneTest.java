package View.game;

import View.ui.Sfx;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** The films of the game: their files are there, and the game always goes on after them. */
class FilmSceneTest {
    @Test
    void everyFilmHasItsPicturesAndItsSound() {
        for (FilmScene.Film film : FilmScene.Film.values()) {
            assertNotNull(getClass().getResource(film.picturesPath()), film.name());
            assertNotNull(getClass().getResource("/sounds/" + film.clip() + ".wav"), film.name());
        }
    }

    @Test
    void skippingGoesOnWithTheGameOnce() {
        FilmScene scene = new FilmScene();
        AtomicInteger done = new AtomicInteger();
        scene.play(FilmScene.Film.PURSUIT, done::incrementAndGet);
        scene.skip();
        scene.skip();
        assertEquals(1, done.get());
        assertFalse(scene.isOpen());
        assertFalse(scene.isVisible());
    }

    @Test
    void leavingTheGameForgetsWhatComesAfterTheFilm() {
        FilmScene scene = new FilmScene();
        AtomicInteger done = new AtomicInteger();
        scene.play(FilmScene.Film.FINAL, done::incrementAndGet);
        boolean played = scene.isOpen();
        scene.close();
        scene.skip();
        assertEquals(played ? 0 : 1, done.get()); // without effects there is no film and the game goes on at once
        assertFalse(scene.isOpen());
    }

    @Test
    void theMusicIsSilentOnlyWhileAFilmIsOn() {
        FilmScene scene = new FilmScene();
        for (FilmScene.Film film : FilmScene.Film.values()) {
            scene.play(film, () -> { });
            assertEquals(scene.isOpen(), Sfx.get().musicHeld(), film.name());
            scene.skip();
            assertFalse(Sfx.get().musicHeld(), film.name());
        }
        scene.play(FilmScene.Film.FINAL, () -> { });
        scene.close(); // the game is left in the middle of the film
        assertFalse(Sfx.get().musicHeld());
    }
}
