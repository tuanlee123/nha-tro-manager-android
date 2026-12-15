package com.example.myapplication.utils;

import android.text.TextUtils;

import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Shared helper for building room filter options (current + historical invoice rooms)
 * with natural sorting and matching invoices by room, month, and year.
 */
public final class RevenueFilterHelper {

    public static final String ALL_ROOMS_LABEL = "Tất cả phòng";

    private RevenueFilterHelper() {
    }

    /**
     * Populates roomNumberMap with live room names and fallback names from invoices,
     * and returns a deduplicated, naturally sorted list of room names (excluding the "All" item).
     */
    public static List<String> buildMergedRoomOptions(
            List<Room> rooms,
            List<Invoice> invoices,
            Map<Long, String> outRoomNumberMap
    ) {
        outRoomNumberMap.clear();
        Set<String> merged = new LinkedHashSet<>();

        if (rooms != null) {
            for (Room r : rooms) {
                if (r == null) continue;
                String num = r.getRoomNumber() != null ? r.getRoomNumber().trim() : "";
                if (!num.isEmpty()) {
                    outRoomNumberMap.put(r.getId(), num);
                    merged.add(num);
                }
            }
        }

        if (invoices != null) {
            for (Invoice inv : invoices) {
                if (inv == null) continue;
                String invRoomNum = inv.getRoomNumber() != null ? inv.getRoomNumber().trim() : "";
                String liveRoomNum = outRoomNumberMap.get(inv.getRoomId());

                if (!invRoomNum.isEmpty()) {
                    merged.add(invRoomNum);
                    if (TextUtils.isEmpty(liveRoomNum)) {
                        outRoomNumberMap.put(inv.getRoomId(), invRoomNum);
                    }
                } else if (!TextUtils.isEmpty(liveRoomNum)) {
                    merged.add(liveRoomNum);
                } else if (inv.getRoomId() > 0) {
                    String fallback = String.valueOf(inv.getRoomId());
                    outRoomNumberMap.put(inv.getRoomId(), fallback);
                    merged.add(fallback);
                }
            }
        }

        List<String> sorted = new ArrayList<>(merged);
        Collections.sort(sorted, RevenueFilterHelper::naturalCompare);
        return sorted;
    }

    /**
     * Formats a raw room name/number for display in the room filter spinner.
     */
    public static String formatRoomLabel(String rawRoomName) {
        if (TextUtils.isEmpty(rawRoomName)) {
            return ALL_ROOMS_LABEL;
        }
        String trimmed = rawRoomName.trim();
        if (trimmed.toLowerCase(Locale.getDefault()).startsWith("phòng")) {
            return trimmed;
        }
        return "Phòng " + trimmed;
    }

    /**
     * Checks whether an invoice matches the selected room filter (empty/null means all rooms).
     */
    public static boolean matchesRoom(Invoice invoice, String selectedRoom, Map<Long, String> roomNumberMap) {
        if (TextUtils.isEmpty(selectedRoom)) {
            return true;
        }
        if (invoice == null) {
            return false;
        }
        String liveName = roomNumberMap != null ? roomNumberMap.get(invoice.getRoomId()) : null;
        if (!TextUtils.isEmpty(liveName) && selectedRoom.equalsIgnoreCase(liveName.trim())) {
            return true;
        }
        String invRoomNum = invoice.getRoomNumber();
        if (!TextUtils.isEmpty(invRoomNum) && selectedRoom.equalsIgnoreCase(invRoomNum.trim())) {
            return true;
        }
        return invoice.getRoomId() > 0 && selectedRoom.equals(String.valueOf(invoice.getRoomId()));
    }

    /**
     * Natural string comparison so "2" < "10" < "101" and "P2" < "P10".
     */
    public static int naturalCompare(String a, String b) {
        if (a == null && b == null) return 0;
        if (a == null) return -1;
        if (b == null) return 1;

        int ia = 0;
        int ib = 0;
        int lenA = a.length();
        int lenB = b.length();

        while (ia < lenA && ib < lenB) {
            char ca = a.charAt(ia);
            char cb = b.charAt(ib);

            if (Character.isDigit(ca) && Character.isDigit(cb)) {
                int startA = ia;
                while (ia < lenA && Character.isDigit(a.charAt(ia))) ia++;
                int startB = ib;
                while (ib < lenB && Character.isDigit(b.charAt(ib))) ib++;

                int cmp = compareNumericChunks(a.substring(startA, ia), b.substring(startB, ib));
                if (cmp != 0) return cmp;
            } else {
                char la = Character.toLowerCase(ca);
                char lb = Character.toLowerCase(cb);
                if (la != lb) {
                    return Character.compare(la, lb);
                }
                ia++;
                ib++;
            }
        }
        return Integer.compare(lenA - ia, lenB - ib);
    }

    private static int compareNumericChunks(String numA, String numB) {
        String trimmedA = stripLeadingZeros(numA);
        String trimmedB = stripLeadingZeros(numB);
        if (trimmedA.length() != trimmedB.length()) {
            return Integer.compare(trimmedA.length(), trimmedB.length());
        }
        int cmp = trimmedA.compareTo(trimmedB);
        if (cmp != 0) {
            return cmp;
        }
        return Integer.compare(numA.length(), numB.length());
    }

    private static String stripLeadingZeros(String s) {
        int i = 0;
        while (i < s.length() && s.charAt(i) == '0') {
            i++;
        }
        return i == s.length() ? "0" : s.substring(i);
    }
}
