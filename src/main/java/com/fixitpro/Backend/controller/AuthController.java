package com.fixitpro.Backend.controller;

import com.fixitpro.Backend.entity.UserEntity;
import com.fixitpro.Backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;

import java.util.*;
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

    private static final Map<String, String> ISSUED_COMPANY_IDS = new ConcurrentHashMap<>(Map.of(
            "FIX-EMP-101", "Karthik (AC Repair)",
            "FIX-EMP-102", "Vignesh (Electrician)",
            "FIX-EMP-103", "Suresh (Plumber)",
            "FIX-PRO-2026", "General Technician Slot",
            "FIX-TECH-99", "Senior Technician Slot"
    ));

    private static final Set<String> BLOCKED_EMAILS = ConcurrentHashMap.newKeySet();
    private static final Map<String, String> SERVICER_APPROVALS = new ConcurrentHashMap<>();
    private static final Map<String, List<String>> WORKER_WARNINGS = new ConcurrentHashMap<>();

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
        boolean valid = ISSUED_COMPANY_IDS.containsKey(cleanId);
        return Map.of(
                "valid", valid,
                "message", valid
                        ? "✅ Company ID Verified (" + ISSUED_COMPANY_IDS.get(cleanId) + ")!"
                        : "❌ Invalid Company ID! Request an official ID from FixItPro Admin."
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
        String cleanEmail = email.trim().toLowerCase();

        if (BLOCKED_EMAILS.contains(cleanEmail)) {
            return Map.of("success", false, "message", "🚫 This account has been blocked by Admin.");
        }
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            return Map.of("success", false, "message", "Account already exists! Please Sign In.");
        }

        if ("SERVICER".equals(role)) {
            String companyId = req.get("companyId") != null ? req.get("companyId").toString().trim().toUpperCase() : "";
            String companyDocName = req.get("companyDocName") != null ? req.get("companyDocName").toString().trim() : "";

            if (!ISSUED_COMPANY_IDS.containsKey(companyId)) {
                return Map.of("success", false, "message", "❌ Invalid Company Verification ID! Contact FixItPro Admin.");
            }
            if (companyDocName.isEmpty()) {
                return Map.of("success", false, "message", "❌ Official Company Certificate file is required!");
            }
            SERVICER_APPROVALS.put(cleanEmail, "APPROVED");
        }

        UserEntity user = new UserEntity();
        user.setName(name);
        user.setEmail(cleanEmail);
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
                        "phone", saved.getPhone() == null ? "" : saved.getPhone(),
                        "role", saved.getRole() == null ? role : saved.getRole()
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

        String cleanEmail = email.trim().toLowerCase();

        if ("admin@fixitpro.com".equals(cleanEmail) && "admin123".equals(password)) {
            return Map.of(
                    "success", true,
                    "message", "Admin Login successful!",
                    "user", Map.of(
                            "id", 0,
                            "name", "FixItPro Master Admin",
                            "email", "admin@fixitpro.com",
                            "phone", "9876543210",
                            "role", "ADMIN"
                    )
            );
        }

        if (BLOCKED_EMAILS.contains(cleanEmail)) {
            return Map.of("success", false, "message", "🚫 Your account is suspended by Admin. Contact support.");
        }

        Optional<UserEntity> userOpt = userRepository.findByEmailIgnoreCase(cleanEmail);
        if (userOpt.isEmpty()) {
            return Map.of("success", false, "accountNotFound", true, "message", "Account not found. Please Create Account!");
        }

        UserEntity user = userOpt.get();
        if (!user.getPassword().equals(password)) {
            return Map.of("success", false, "message", "Wrong password! Click Forgot Password to reset.");
        }

        String approval = SERVICER_APPROVALS.getOrDefault(cleanEmail, "APPROVED");
        if ("SERVICER".equalsIgnoreCase(user.getRole()) && "REJECTED".equals(approval)) {
            return Map.of("success", false, "message", "❌ Your technician verification was rejected by Admin.");
        }

        return Map.of(
                "success", true,
                "message", "Login successful!",
                "user", Map.of(
                        "id", user.getId(),
                        "name", user.getName(),
                        "email", user.getEmail(),
                        "phone", user.getPhone() == null ? "" : user.getPhone(),
                        "role", user.getRole() == null ? "CLIENT" : user.getRole()
                )
        );
    }

    @GetMapping("/admin/overview")
    public Map<String, Object> getAdminOverview() {
        List<UserEntity> allUsers = userRepository.findAll();
        List> usersList = new ArrayList<>();

        for (UserEntity u : allUsers) {
            String em = u.getEmail() != null ? u.getEmail().toLowerCase() : "";
            Map<String, Object> map = new HashMap<>();
            map.put("id", u.getId());
            map.put("name", u.getName());
            map.put("email", u.getEmail());
            map.put("phone", u.getPhone() == null ? "" : u.getPhone());
            map.put("role", u.getRole() == null ? "CLIENT" : u.getRole().toUpperCase());
            map.put("blocked", BLOCKED_EMAILS.contains(em));
            map.put("approvalStatus", SERVICER_APPROVALS.getOrDefault(em, "APPROVED"));
            usersList.add(map);
        }

        return Map.of(
                "users", usersList,
                "issuedCompanyIds", ISSUED_COMPANY_IDS
        );
    }

    @PostMapping("/admin/generate-company-id")
    public Map<String, Object> generateCompanyId(@RequestBody Map<String, String> req) {
        String customId = req.get("companyId");
        String assignedTo = req.get("assignedTo") != null && !req.get("assignedTo").trim().isEmpty()
                ? req.get("assignedTo").trim()
                : "New Technician";

        String finalId = (customId != null && !customId.trim().isEmpty())
                ? customId.trim().toUpperCase()
                : "FIX-EMP-" + (100 + new Random().nextInt(900));

        ISSUED_COMPANY_IDS.put(finalId, assignedTo);
        return Map.of(
                "success", true,
                "companyId", finalId,
                "issuedCompanyIds", ISSUED_COMPANY_IDS,
                "message", "✅ Generated Company Verification ID: " + finalId
        );
    }

    @DeleteMapping("/admin/company-id/{code}")
    public Map<String, Object> revokeCompanyId(@PathVariable String code) {
        ISSUED_COMPANY_IDS.remove(code.toUpperCase());
        return Map.of(
                "success", true,
                "issuedCompanyIds", ISSUED_COMPANY_IDS,
                "message", "Revoked Company ID: " + code
        );
    }

    @PostMapping("/admin/add-user")
    public Map<String, Object> adminAddUser(@RequestBody Map<String, String> req) {
        String name = req.get("name");
        String email = req.get("email");
        String phone = req.get("phone");
        String password = req.get("password") != null && !req.get("password").isEmpty() ? req.get("password") : "123456";
        String role = req.get("role") != null ? req.get("role").toUpperCase() : "CLIENT";

        if (email == null || email.trim().isEmpty() || name == null || name.trim().isEmpty()) {
            return Map.of("success", false, "message", "Name and Email are required!");
        }
        String cleanEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            return Map.of("success", false, "message", "User with this email already exists!");
        }

        UserEntity u = new UserEntity();
        u.setName(name.trim());
        u.setEmail(cleanEmail);
        u.setPhone(phone != null ? phone.trim() : "");
        u.setPassword(password);
        u.setRole(role);
        userRepository.save(u);

        return Map.of("success", true, "message", "✅ " + role + " account created by Admin!");
    }

    @PutMapping("/admin/toggle-block")
    public Map<String, Object> toggleBlockUser(@RequestBody Map<String, String> req) {
        String email = req.get("email");
        if (email == null) return Map.of("success", false);
        String cleanEmail = email.trim().toLowerCase();

        if (BLOCKED_EMAILS.contains(cleanEmail)) {
            BLOCKED_EMAILS.remove(cleanEmail);
            return Map.of("success", true, "blocked", false, "message", "✅ Account Unblocked!");
        } else {
            BLOCKED_EMAILS.add(cleanEmail);
            return Map.of("success", true, "blocked", true, "message", "🚫 Account Blocked!");
        }
    }

    @PostMapping("/admin/warn-worker")
    public Map<String, Object> warnWorker(@RequestBody Map<String, String> req) {
        String workerName = req.get("workerName");
        String reason = req.get("reason");
        if (workerName == null || reason == null) return Map.of("success", false);

        WORKER_WARNINGS.computeIfAbsent(workerName.trim().toLowerCase(), k -> new ArrayList<>()).add(reason);
        return Map.of("success", true, "message", "⚠️ Official Warning issued to " + workerName + "!");
    }

    @GetMapping("/worker-warnings/{name}")
    public List<String> getWorkerWarnings(@PathVariable String name) {
        return WORKER_WARNINGS.getOrDefault(name.trim().toLowerCase(), List.of());
    }

    @PutMapping("/admin/servicer-status")
    public Map<String, Object> updateServicerApproval(@RequestBody Map<String, String> req) {
        String email = req.get("email");
        String status = req.get("status");
        if (email != null && status != null) {
            SERVICER_APPROVALS.put(email.trim().toLowerCase(), status.toUpperCase());
        }
        return Map.of("success", true, "message", "Updated technician status to " + status);
    }

    @DeleteMapping("/admin/user/{id}")
    public Map<String, Object> deleteUser(@PathVariable Long id) {
        if (userRepository.existsById(id)) {
            userRepository.deleteById(id);
            return Map.of("success", true, "message", "🗑️ User deleted from database.");
        }
        return Map.of("success", false, "message", "User not found.");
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