package com.realisticlife.toilet;

import java.util.Locale;

public enum ToiletNeed {
    URINATION,
    DEFECATION;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
