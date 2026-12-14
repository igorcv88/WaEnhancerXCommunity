package com.waenhancer.xposed.core;

import java.util.function.Predicate;

final class ContactLookup {
    private ContactLookup() {}

    static boolean confirmedUnsaved(String phone, String lid, Predicate<String> saved) {
        boolean hasPhone = phone != null && !phone.isEmpty();
        boolean hasLid = lid != null && !lid.isEmpty() && !lid.equals(phone);
        if (!hasPhone && !hasLid) return false;
        return !(hasPhone && saved.test(phone)) && !(hasLid && saved.test(lid));
    }
}
