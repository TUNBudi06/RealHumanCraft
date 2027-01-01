package io.github.realhumancraft;

/** A path navigation that Rust can lead; mixin/NavigationMixin gives it to all of them. */
public interface Led {
    /** One tick of following Rust's path in place of the game's own; false if Rust does not lead this one. */
    boolean rhc$led();

    /** The walk under way, if any, planned again by whoever finds paths now. */
    void rhc$again();
}
