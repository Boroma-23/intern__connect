package com.internconnect;

import com.internconnect.common.CryptoUtil;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CryptoUtilTest {
    @Test
    void hmacSha256VerifiesRazorpaySignatureShape() {
        String sig = CryptoUtil.hmacSha256Hex("test_secret", "order_123|pay_456");
        assertEquals(64, sig.length());
        assertTrue(CryptoUtil.constantTimeEquals(sig, CryptoUtil.hmacSha256Hex("test_secret", "order_123|pay_456")));
        assertFalse(CryptoUtil.constantTimeEquals(sig, CryptoUtil.hmacSha256Hex("wrong_secret", "order_123|pay_456")));
    }

    @Test
    void otpIsAlwaysSixDigits() {
        for (int i = 0; i < 50; i++) {
            String otp = CryptoUtil.generateOtp6();
            assertTrue(otp.matches("^\\d{6}$"), "Expected 6-digit OTP, got: " + otp);
        }
    }

    @Test
    void sha256IsDeterministic() {
        assertEquals(CryptoUtil.sha256Hex("hello"), CryptoUtil.sha256Hex("hello"));
        assertNotEquals(CryptoUtil.sha256Hex("hello"), CryptoUtil.sha256Hex("world"));
    }
}
