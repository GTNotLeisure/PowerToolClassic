package com.powertoolclassic.status;

import java.util.Set;

import com.powertoolclassic.PowerToolClassic;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

// Other mods' code can fail on every refresh, so each failing class is logged once.
public class FailureLog {

    private final Set<String> failed = new ObjectOpenHashSet<>();
    private final String message;

    public FailureLog(String message) {
        this.message = message;
    }

    public void report(Class<?> source, Throwable error) {
        if (failed.add(source.getName())) PowerToolClassic.LOG.warn(message, source.getName(), error);
    }
}
