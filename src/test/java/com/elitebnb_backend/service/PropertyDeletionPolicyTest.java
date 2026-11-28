package com.elitebnb_backend.service;

import com.elitebnb_backend.entity.Property;
import com.elitebnb_backend.repository.BookingRepository;
import com.elitebnb_backend.repository.ConversationRepository;
import com.elitebnb_backend.repository.FavoriteRepository;
import com.elitebnb_backend.repository.NotificationRepository;
import com.elitebnb_backend.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PropertyDeletionPolicyTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private FavoriteRepository favoriteRepository;

    @Mock
    private NotificationRepository notificationRepository;

    private PropertyDeletionPolicy policy;
    private Property property;

    @BeforeEach
    void setUp() {
        policy = new PropertyDeletionPolicy(
                bookingRepository,
                reviewRepository,
                conversationRepository,
                favoriteRepository,
                notificationRepository
        );
        property = new Property();
    }

    @Test
    void listingWithBookingsIsNotDeletedAndHostIsToldToDeactivate() {
        when(bookingRepository.existsByProperty(property)).thenReturn(true);

        assertThatThrownBy(() -> policy.prepareForDeletion(property))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Deactivate");

        verify(favoriteRepository, never()).deleteByProperty(property);
        verify(notificationRepository, never()).detachProperty(property);
    }

    @Test
    void listingWithReviewsOrConversationsIsNotDeleted() {
        when(reviewRepository.existsByProperty(property)).thenReturn(true);

        assertThatThrownBy(() -> policy.prepareForDeletion(property))
                .hasMessage(PropertyDeletionPolicy.HAS_HISTORY_MESSAGE);
    }

    @Test
    void listingWithoutHistoryHasFavoritesAndNotificationsCleared() {
        policy.prepareForDeletion(property);

        verify(favoriteRepository).deleteByProperty(property);
        verify(notificationRepository).detachProperty(property);
    }
}
