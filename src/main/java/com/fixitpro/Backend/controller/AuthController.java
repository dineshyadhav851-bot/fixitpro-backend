package com.fixitpro.Backend.controller;

import com.fixitpro.Backend.entity.UserEntity;
import com.fixitpro.Backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:dineshyadhav851@gmail.com}")
    private String senderEmail;

    private final Map<String, String> otpStore = new ConcurrentHashMap<>();

    // Official Company-Issued Verification IDs for Approved Servicers
    private static final Set<String> VALID_COMPANY_IDS = Set.of(
            "FIX-EMP-101",
            "FIX-EMP-102",
            "FIX-EMP-103",
            "FIX-PRO-2026",
            "FIX-TECH-99"
    );

    @PostMapping("/check-email")
    public Map<String, Object> checkEmail(@RequestBody Map<String, String> req) {
        String email = req.get("email");
        if (email == null || email.trim().isEmpty()) {
            return Map.of("exists", false, "message", "Email required");
        }
        boolean exists = userRepository.existsByEmailIgnoreCase(email.trim());
        return Map.of(
                "exists", exists,
                "message", exists ? "Account found! Please Sign In." : "No account found. Please Create Account."
        );
    }

    @PostMapping("/verify-company-id")
    public Map<String, Object> verifyCompanyId(@RequestBody Map<String, String> req) {
        String companyId = req.get("companyId");
        if (companyId == null || companyId.trim().isEmpty()) {
            return Map.of("valid", false, "message", "Company Verification ID is required!");
        }
        String cleanId = companyId.trim().toUpperCase();
        boolean valid = VALID_COMPANY_IDS.contains(cleanId);
        return Map.of(
                "valid", valid,
                "message", valid
                        ? "✅ Company ID Verified! Official FixItPro Technician."
                        : "❌ Invalid Company ID! Only FixItPro company-approved technicians can register."
        );
    }

    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody Map<String, Object> req) {
        String email = req.get("email") != null ? req.get("email").toString() : null;
        String password = req.get("password") != null ? req.get("password").toString() : null;
        String name = req.get("name") != null ? req.get("name").toString() : "";
        String phone = req.get("phone") != null ? req.get("phone").toString() : "";
        String role = req.get("role") != null && !req.get("role").toString().isEmpty()
                ? req.get("role").toString().toUpperCase()
                : "CLIENT";

        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            return Map.of("success", false, "message", "Email and Password are required");
        }
        if (userRepository.existsByEmailIgnoreCase(email.trim())) {
            return Map.of("success", false, "message", "Account already exists! Please Sign In.");
        }

        // Strict Company Verification Check for Servicers
        if ("SERVICER".equals(role)) {
            String companyId = req.get("companyId") != null ? req.get("companyId").toString().trim().toUpperCase() : "";
            String companyDocName = req.get("companyDocName") != null ? req.get("companyDocName").toString().trim() : "";

            if (!VALID_COMPANY_IDS.contains(companyId)) {
                return Map.of("success", false, "message", "❌ Invalid Company Verification ID! Contact FixItPro HR for official ID.");
            }
            if (companyDocName.isEmpty()) {
                return Map.of("success", false, "message", "❌ Official Company Certificate file is required!");
            }
        }

        UserEntity user = new UserEntity();
        user.setName(name);
        user.setEmail(email.trim().toLowerCase());
        user.setPhone(phone);
        user.setPassword(password);
        user.setRole(role);

        UserEntity saved = userRepository.save(user);
        return Map.of(
                "success", true,
                "message", "Account created successfully!",
                "user", Map.of(
                        "id", saved.getId(),
                        "name", saved.getName(),
                        "email", saved.getEmail(),
                        "phone", saved.getPhone() == null ? "" : saved.getPhone()
                )
        );
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> req) {
        String email = req.get("email");
        String password = req.get("password");

        if (email == null || password == null) {
            return Map.of("success", false, "message", "Email and Password required");
        }

        Optional<UserEntity> userOpt = userRepository.findByEmailIgnoreCase(email.trim());
        if (userOpt.isEmpty()) {
            return Map.of("success", false, "accountNotFound", true, "message", "Account not found. Please Create Account!");
        }

        UserEntity user = userOpt.get();
        if (!user.getPassword().equals(password)) {
            return Map.of("success", false, "message", "Wrong password! Click Forgot Password to reset.");
        }

        return Map.of(
                "success", true,
                "message", "Login successful!",
                "user", Map.of(
                        "id", user.getId(),
                        "name", user.getName(),
                        "email", user.getEmail(),
                        "phone", user.getPhone() == null ? "" : user.getPhone()
                )
        );
    }

    @PostMapping("/send-otp")
    public Map<String, Object> sendOtp(@RequestBody Map<String, String> req) {
        String email = req.get("email");

        if (email == null || email.trim().isEmpty()) {
            return Map.of("success", false, "message", "Please enter a valid Gmail address!");
        }

        String cleanEmail = email.trim().toLowerCase();
        String otp = String.format("%04d", new Random().nextInt(10000));
        otpStore.put(cleanEmail, otp);

        if (mailSender == null) {
            return Map.of("success", false, "message", "Mail service not configured in backend.");
        }

        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(senderEmail);
            msg.setTo(cleanEmail);
            msg.setSubject("FixItPro Verification OTP: " + otp);
            msg.setText("Hello,\n\nYour FixItPro 4-digit verification OTP is: " + otp + "\n\nPlease enter this code on your Laptop or Mobile screen to verify your account.\n\n- FixItPro Team");
            mailSender.send(msg);
            System.out.println("Real Gmail OTP sent to: " + cleanEmail);
            return Map.of("success", true, "message", "📧 4-digit OTP sent to " + cleanEmail + "!");
        } catch (Exception e) {
            e.printStackTrace();
            return Map.of("success", false, "message", "Failed to send email. Check Gmail App Password in application.properties.");
        }
    }

    @PostMapping("/verify-otp")
    public Map<String, Object> verifyOtp(@RequestBody Map<String, String> req) {
        String email = req.get("email") != null ? req.get("email") : req.get("target");
        String otp = req.get("otp");

        if (email == null || otp == null) {
            return Map.of("success", false, "message", "Missing email or OTP");
        }

        String savedOtp = otpStore.get(email.trim().toLowerCase());
        if (savedOtp != null && savedOtp.equals(otp.trim())) {
            return Map.of("success", true, "message", "Gmail OTP Verified!");
        }

        return Map.of("success", false, "message", "Invalid or Expired OTP!");
    }

    @PostMapping("/reset-password")
    public Map<String, Object> resetPassword(@RequestBody Map<String, String> req) {
        String email = req.get("email");
        String otp = req.get("otp");
        String newPassword = req.get("newPassword");

        if (email == null || otp == null || newPassword == null) {
            return Map.of("success", false, "message", "All fields are required");
        }

        String key = email.trim().toLowerCase();
        String savedOtp = otpStore.get(key);
        if (savedOtp == null || !savedOtp.equals(otp.trim())) {
            return Map.of("success", false, "message", "Invalid OTP! Request a new OTP.");
        }

        Optional<UserEntity> userOpt = userRepository.findByEmailIgnoreCase(key);
        if (userOpt.isEmpty()) {
            return Map.of("success", false, "message", "Account not found. Please Create Account.");
        }

        UserEntity user = userOpt.get();
        user.setPassword(newPassword);
        userRepository.save(user);
        otpStore.remove(key);

        return Map.of("success", true, "message", "Password updated successfully! Please Sign In.");
    }
}