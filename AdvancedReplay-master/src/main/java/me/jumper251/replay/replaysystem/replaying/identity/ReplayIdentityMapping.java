package me.jumper251.replay.replaysystem.replaying.identity;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class ReplayIdentityMapping {

    private final String prefix;

    private final Map<String, String> realToAnon;
    private final Map<String, ReplayIdentity> anonToReal;

    private int counter;

    public ReplayIdentityMapping(String prefix) {
        this.prefix = prefix;
        this.realToAnon = new LinkedHashMap<>();
        this.anonToReal = new LinkedHashMap<>();
        this.counter = 0;
    }

    public synchronized String getOrCreateAnonymousName(String realName, UUID uuid) {
        if (realName == null) return null;

        String existing = realToAnon.get(realName);
        if (existing != null) {
            ReplayIdentity identity = anonToReal.get(existing);
            if (identity != null && identity.getUuid() == null && uuid != null) {
                anonToReal.put(existing, new ReplayIdentity(uuid, realName));
            }
            return existing;
        }

        String anonName = String.format("%s-%03d", prefix, ++counter);
        realToAnon.put(realName, anonName);
        anonToReal.put(anonName, new ReplayIdentity(uuid, realName));

        return anonName;
    }

    public synchronized String getAnonymousName(String realName) {
        return realToAnon.get(realName);
    }

    public synchronized ReplayIdentity getRealIdentity(String anonymousName) {
        return anonToReal.get(anonymousName);
    }

    public synchronized Map<String, String> getRealToAnonymousNames() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(realToAnon));
    }

    public synchronized Map<String, ReplayIdentity> getAnonymousToRealIdentities() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(anonToReal));
    }

    public synchronized String replaceRealNames(String text) {
        if (text == null || text.isEmpty()) return text;

        String result = text;
        for (Map.Entry<String, String> entry : realToAnon.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                result = result.replace(entry.getKey(), entry.getValue());
            }
        }

        return result;
    }
}
