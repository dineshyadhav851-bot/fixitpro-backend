package com.fixitpro.Backend.controller;

import com.fixitpro.Backend.entity.Bookingentity;
import com.fixitpro.Backend.repository.BookingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bookings")
@CrossOrigin(origins = "*")
public class BookingController {

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    private final String UPLOAD_DIR = System.getProperty("user.dir") + "/uploads/";

    @GetMapping
    public List<Bookingentity> getAllBookings() {
        return bookingRepository.findAllByOrderByIdDesc();
    }

    @PostMapping
    public ResponseEntity<?> createBooking(@RequestBody Bookingentity booking) {
        if (booking.getStatus() == null || booking.getStatus().isEmpty()) {
            booking.setStatus("Pending");
        }
        if (booking.getPaymentStatus() == null || booking.getPaymentStatus().isEmpty()) {
            booking.setPaymentStatus("UNPAID");
        }
        if (booking.getPaymentMethod() == null || booking.getPaymentMethod().isEmpty()) {
            booking.setPaymentMethod("NONE");
        }

        boolean alreadyLocked = bookingRepository.existsByAssignedServicerAndBookingDateAndTimeSlotAndStatusNotIn(
                booking.getAssignedServicer(),
                booking.getBookingDate(),
                booking.getTimeSlot(),
                List.of("Completed", "Rejected", "Cancelled")
        );

        if (alreadyLocked) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Servicer is already booked for this slot."));
        }

        Bookingentity saved = bookingRepository.save(booking);

        if (mailSender != null && saved.getCustomerEmail() != null && !saved.getCustomerEmail().isEmpty()) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setTo(saved.getCustomerEmail());
                msg.setSubject("FixItPro Slot Confirmed — #" + saved.getId());
                msg.setText("Hi " + saved.getCustomerName() + ",\n\nYour slot is confirmed!\nService: "
                        + saved.getServiceTitle() + "\nPartner: " + saved.getAssignedServicer()
                        + "\nDate & Slot: " + saved.getBookingDate() + " (" + saved.getTimeSlot()
                        + ")\nAddress: " + saved.getAddress() + "\n\n- FixItPro Team");
                mailSender.send(msg);
            } catch (Exception ignored) {}
        }

        return ResponseEntity.ok(saved);
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<Bookingentity> updateStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return bookingRepository.findById(id).map(b -> {
            b.setStatus(body.get("status"));
            return ResponseEntity.ok(bookingRepository.save(b));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/bill")
    public ResponseEntity<Bookingentity> saveFinalBill(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return bookingRepository.findById(id).map(b -> {
            b.setStatus("Completed");
            if (body.get("serviceCharge") != null) b.setServiceCharge(Double.valueOf(body.get("serviceCharge").toString()));
            if (body.get("price") != null) b.setPrice(Double.valueOf(body.get("price").toString()));
            if (body.get("workSummary") != null) b.setWorkSummary(body.get("workSummary").toString());
            if (body.get("materialsJson") != null) b.setMaterialsJson(body.get("materialsJson").toString());
            if (b.getPaymentStatus() == null || b.getPaymentStatus().isEmpty()) {
                b.setPaymentStatus("UNPAID");
            }
            return ResponseEntity.ok(bookingRepository.save(b));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/payment")
    public ResponseEntity<Bookingentity> updatePayment(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return bookingRepository.findById(id).map(b -> {
            if (body.get("paymentMethod") != null) {
                b.setPaymentMethod(body.get("paymentMethod").toUpperCase());
            }
            if (body.get("paymentStatus") != null) {
                b.setPaymentStatus(body.get("paymentStatus").toUpperCase());
            }
            return ResponseEntity.ok(bookingRepository.save(b));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/upload-proof")
    public ResponseEntity<?> uploadProof(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        boolean validType = originalName.endsWith(".jpg")
                || originalName.endsWith(".jpeg")
                || originalName.endsWith(".png")
                || originalName.endsWith(".webp")
                || originalName.endsWith(".pdf");

        if (!validType) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "❌ Only official JPG, PNG, WEBP, or PDF proof files are accepted!"));
        }

        return bookingRepository.findById(id).map(b -> {
            try {
                File dir = new File(UPLOAD_DIR);
                if (!dir.exists()) dir.mkdirs();
                String fileName = "proof_" + id + "_" + System.currentTimeMillis() + "_" + file.getOriginalFilename();
                Path filePath = Paths.get(UPLOAD_DIR + fileName);
                Files.write(filePath, file.getBytes());
                b.setProofImageUrl("http://localhost:8080/uploads/" + fileName);
                return ResponseEntity.ok(bookingRepository.save(b));
            } catch (Exception e) {
                return ResponseEntity.internalServerError().<Bookingentity>build();
            }
        }).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/rating")
    public ResponseEntity<Bookingentity> updateRating(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        return bookingRepository.findById(id).map(b -> {
            b.setRating(body.get("rating"));
            return ResponseEntity.ok(bookingRepository.save(b));
        }).orElse(ResponseEntity.notFound().build());
    }
}