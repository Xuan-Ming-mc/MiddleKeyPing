package dev.middlekeyping.client;

/** Client-local display preference for every received ping and ping entity outline. */
public final class PingVisibility {
    private boolean visible = true;

    public boolean isVisible() {
        return visible;
    }

    public boolean toggle() {
        visible = !visible;
        return visible;
    }
}
