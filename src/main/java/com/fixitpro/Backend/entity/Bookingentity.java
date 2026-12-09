package com.fixitpro.Backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "bookings")
public class Bookingentity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String serviceTitle;
    private String category;
    private String estimatedRange;
    private String assignedServicer;

    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String altPhone;

    @Column(length = 500)
    private String address;

    private String bookingDate;
    private String timeSlot;

    @Column(length = 500)
    private String issueNotes;

    private String status;

    private Double serviceCharge = 0.0;
    private Double price = 0.0;

    @Column(length = 1000)
    private String workSummary;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String materialsJson;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String proofImageUrl;

    private Integer rating = 0;

    private String paymentMethod = "NONE";
    private String paymentStatus = "UNPAID";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getServiceTitle() { return serviceTitle; }
    public void setServiceTitle(String serviceTitle) { this.serviceTitle = serviceTitle; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getEstimatedRange() { return estimatedRange; }
    public void setEstimatedRange(String estimatedRange) { this.estimatedRange = estimatedRange; }

    public String getAssignedServicer() { return assignedServicer; }
    public void setAssignedServicer(String assignedServicer) { this.assignedServicer = assignedServicer; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }

    public String getCustomerPhone() { return customerPhone; }
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }

    public String getAltPhone() { return altPhone; }
    public void setAltPhone(String altPhone) { this.altPhone = altPhone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getBookingDate() { return bookingDate; }
    public void setBookingDate(String bookingDate) { this.bookingDate = bookingDate; }

    public String getTimeSlot() { return timeSlot; }
    public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }

    public String getIssueNotes() { return issueNotes; }
    public void setIssueNotes(String issueNotes) { this.issueNotes = issueNotes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Double getServiceCharge() { return serviceCharge; }
    public void setServiceCharge(Double serviceCharge) { this.serviceCharge = serviceCharge; }

    public Double getPrice() { return price; }
    public void setPrice(Double price) { this.price = price; }

    public String getWorkSummary() { return workSummary; }
    public void setWorkSummary(String workSummary) { this.workSummary = workSummary; }

    public String getMaterialsJson() { return materialsJson; }
    public void setMaterialsJson(String materialsJson) { this.materialsJson = materialsJson; }

    public String getProofImageUrl() { return proofImageUrl; }
    public void setProofImageUrl(String proofImageUrl) { this.proofImageUrl = proofImageUrl; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
}