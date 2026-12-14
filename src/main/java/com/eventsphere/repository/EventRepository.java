package com.eventsphere.repository;

import com.eventsphere.model.Event;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface EventRepository extends MongoRepository<Event, String> {
    List<Event> findAllByOrderByCreatedAtDesc();
    List<Event> findByOrganizerIdOrderByCreatedAtDesc(String organizerId);
    List<Event> findByCategoryIgnoreCaseOrderByCreatedAtDesc(String category);
    List<Event> findByPopularEventTrueOrderByCreatedAtDesc();
}
