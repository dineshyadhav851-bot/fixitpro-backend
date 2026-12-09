package com.fixitpro.Backend.repository;



import com.fixitpro.Backend.entity.Bookingentity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface BookingRepository extends JpaRepository<Bookingentity, Long> {
    List<Bookingentity> findAllByOrderByIdDesc();

    boolean existsByAssignedServicerAndBookingDateAndTimeSlotAndStatusNotIn(
            String assignedServicer, String bookingDate, String timeSlot, List<String> statuses);
}