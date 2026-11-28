package com.elitebnb_backend.service;

import com.elitebnb_backend.entity.Property;
import com.elitebnb_backend.repository.BookingRepository;
import com.elitebnb_backend.repository.ConversationRepository;
import com.elitebnb_backend.repository.FavoriteRepository;
import com.elitebnb_backend.repository.NotificationRepository;
import com.elitebnb_backend.repository.ReviewRepository;
import org.springframework.stereotype.Component;

/**
 * Decides whether a listing can be hard-deleted and clears the light references
 * that would otherwise block the delete with a foreign-key violation.
 *
 * Bookings, reviews and conversations are guest history (and bookings carry
 * payments), so a listing that has any of them is never deleted; the host is
 * asked to deactivate it instead, which hides it from guests.
 */
@Component
public class PropertyDeletionPolicy {

    static final String HAS_HISTORY_MESSAGE =
            "This listing has bookings, reviews or guest messages, so it can't be deleted. "
                    + "Deactivate it instead to hide it from guests.";

    private final BookingRepository bookingRepository;
    private final ReviewRepository reviewRepository;
    private final ConversationRepository conversationRepository;
    private final FavoriteRepository favoriteRepository;
    private final NotificationRepository notificationRepository;

    public PropertyDeletionPolicy(
            BookingRepository bookingRepository,
            ReviewRepository reviewRepository,
            ConversationRepository conversationRepository,
            FavoriteRepository favoriteRepository,
            NotificationRepository notificationRepository
    ) {
        this.bookingRepository = bookingRepository;
        this.reviewRepository = reviewRepository;
        this.conversationRepository = conversationRepository;
        this.favoriteRepository = favoriteRepository;
        this.notificationRepository = notificationRepository;
    }

    /**
     * Throws when the listing has guest history; otherwise removes favorites and
     * unlinks notifications so the property row can be deleted.
     * Must run inside the caller's transaction.
     */
    public void prepareForDeletion(Property property) {
        if (bookingRepository.existsByProperty(property)
                || reviewRepository.existsByProperty(property)
                || conversationRepository.existsByProperty(property)) {
            throw new RuntimeException(HAS_HISTORY_MESSAGE);
        }

        favoriteRepository.deleteByProperty(property);
        notificationRepository.detachProperty(property);
    }
}
