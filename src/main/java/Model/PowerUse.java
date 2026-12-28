package Model;

/**
 * One way to use a power right now, like a {@link Move} for the dice.
 *
 * @param piece the piece it is used on, or null for a power without one
 */
public record PowerUse(Power power, Piece piece) { }
