package com.softbankrobotics.pepper.pepperGPT;

/** Monotonic clock policy. Only HUMAN activity resets the deadline. */
final class LiveIdlePolicy {
    private final long timeout;
    private long lastHuman;
    LiveIdlePolicy(long timeout,long now){this.timeout=timeout;lastHuman=now;}
    synchronized void human(long now){lastHuman=Math.max(lastHuman,now);}
    synchronized long remaining(long now){return timeout<=0?Long.MAX_VALUE:Math.max(0,timeout-Math.max(0,now-lastHuman));}
}
