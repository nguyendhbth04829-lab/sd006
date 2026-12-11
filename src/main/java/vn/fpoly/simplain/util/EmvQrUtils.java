package vn.fpoly.simplain.util;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tiện ích tạo chuỗi EMVCo QR động (VietQR / ShopeePay Napas 247)
 * từ chuỗi EMVCo QR tĩnh gốc: tự động chèn số tiền (Tag 54), nội dung (Tag 62/08)
 * và tính lại mã kiểm tra CRC16-CCITT-FALSE (Tag 63).
 */
public final class EmvQrUtils {

    private EmvQrUtils() {
    }

    /**
     * Tính CRC16-CCITT-FALSE (polynomial 0x1021, init 0xFFFF) theo chuẩn EMVCo.
     */
    public static String crc16CcittFalse(String input) {
        if (input == null) {
            return "0000";
        }
        int crc = 0xFFFF;
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) {
            crc ^= (b & 0xFF) << 8;
            for (int j = 0; j < 8; j++) {
                if ((crc & 0x8000) != 0) {
                    crc = ((crc << 1) ^ 0x1021) & 0xFFFF;
                } else {
                    crc = (crc << 1) & 0xFFFF;
                }
            }
        }
        return String.format("%04X", crc);
    }

    /**
     * Sinh chuỗi EMVCo QR động có nhúng số tiền và nội dung chuyển khoản từ chuỗi EMVCo tĩnh gốc.
     */
    public static String taoChuoiEmvQrDong(String baseEmvQr, long amount, String description) {
        if (baseEmvQr == null || baseEmvQr.isBlank()) {
            return "";
        }
        String trimmed = baseEmvQr.trim();
        if (!trimmed.startsWith("000201")) {
            return trimmed;
        }

        Map<String, String> tags = new LinkedHashMap<>();
        int idx = 0;
        while (idx + 4 <= trimmed.length()) {
            String tag = trimmed.substring(idx, idx + 2);
            int len;
            try {
                len = Integer.parseInt(trimmed.substring(idx + 2, idx + 4));
            } catch (NumberFormatException ex) {
                return trimmed;
            }
            if (len < 0 || idx + 4 + len > trimmed.length()) {
                return trimmed;
            }
            String value = trimmed.substring(idx + 4, idx + 4 + len);
            idx += 4 + len;

            if ("63".equals(tag) || "54".equals(tag) || "62".equals(tag)) {
                continue;
            }
            tags.put(tag, value);
        }

        // Tag 01: "12" = QR động (có sẵn số tiền), "11" = QR tĩnh
        tags.put("01", amount > 0 ? "12" : "11");

        StringBuilder body = new StringBuilder();
        for (Map.Entry<String, String> entry : tags.entrySet()) {
            String tag = entry.getKey();
            String val = entry.getValue();
            body.append(formatTlv(tag, val));
            if ("53".equals(tag) && amount > 0) {
                body.append(formatTlv("54", String.valueOf(amount)));
            }
        }
        if (!tags.containsKey("53") && amount > 0) {
            body.append(formatTlv("54", String.valueOf(amount)));
        }

        String descClean = chuanHoaNoiDungAscii(description);
        if (!descClean.isEmpty()) {
            String subTag08 = formatTlv("08", descClean);
            body.append(formatTlv("62", subTag08));
        }

        String beforeCrc = body + "6304";
        return beforeCrc + crc16CcittFalse(beforeCrc);
    }

    /**
     * Trích xuất số tài khoản / mã định danh ví từ Tag 38 của chuỗi EMVCo VietQR/ShopeePay.
     */
    public static String trichXuatTaiKhoanTuTag38(String emvQr) {
        if (emvQr == null || emvQr.isBlank()) {
            return null;
        }
        String trimmed = emvQr.trim();
        int idx = 0;
        while (idx + 4 <= trimmed.length()) {
            String tag = trimmed.substring(idx, idx + 2);
            int len;
            try {
                len = Integer.parseInt(trimmed.substring(idx + 2, idx + 4));
            } catch (NumberFormatException ex) {
                return null;
            }
            if (len < 0 || idx + 4 + len > trimmed.length()) {
                return null;
            }
            String val = trimmed.substring(idx + 4, idx + 4 + len);
            idx += 4 + len;
            if ("38".equals(tag)) {
                // Tag 38 chứa subtag 01 (Merchant/Beneficiary), trong đó subtag 01 là Account Number
                int sIdx = 0;
                while (sIdx + 4 <= val.length()) {
                    String sTag = val.substring(sIdx, sIdx + 2);
                    int sLen = Integer.parseInt(val.substring(sIdx + 2, sIdx + 4));
                    if (sLen < 0 || sIdx + 4 + sLen > val.length()) break;
                    String sVal = val.substring(sIdx + 4, sIdx + 4 + sLen);
                    sIdx += 4 + sLen;
                    if ("01".equals(sTag)) {
                        int aIdx = 0;
                        while (aIdx + 4 <= sVal.length()) {
                            String aTag = sVal.substring(aIdx, aIdx + 2);
                            int aLen = Integer.parseInt(sVal.substring(aIdx + 2, aIdx + 4));
                            if (aLen < 0 || aIdx + 4 + aLen > sVal.length()) break;
                            String aVal = sVal.substring(aIdx + 4, aIdx + 4 + aLen);
                            aIdx += 4 + aLen;
                            if ("01".equals(aTag)) {
                                return aVal;
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    private static String formatTlv(String tag, String value) {
        String safeVal = value != null ? value : "";
        return tag + String.format("%02d", safeVal.length()) + safeVal;
    }

    private static String chuanHoaNoiDungAscii(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .replaceAll("[^A-Za-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return normalized.length() > 40 ? normalized.substring(0, 40).trim() : normalized;
    }
}
