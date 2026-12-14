package com.eventsphere.repository;

import com.eventsphere.model.Booking;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface BookingRepository extends MongoRepository<Booking, String> {
    List<Booking> findByUserIdOrderByCreatedAtDesc(String userId);
    List<Booking> findByEventIdOrderByCreatedAtDesc(String eventId);
}
