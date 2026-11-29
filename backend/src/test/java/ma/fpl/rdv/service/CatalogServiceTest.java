package ma.fpl.rdv.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import ma.fpl.rdv.dto.response.SlotDetailResponse;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.exception.ErrorCode;
import ma.fpl.rdv.mapper.CatalogMapper;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.ServiceTypeRepository;
import ma.fpl.rdv.repository.SlotRepository;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;

@ExtendWith(MockitoExtension.class)
final class CatalogServiceTest {

	private static final Instant NOW = Instant.parse("2026-07-15T10:00:00Z");
	private static final LocalDate DAY = LocalDate.of(2035, 1, 10);
	private static final LocalTime START = LocalTime.of(9, 0);

	@Mock
	private ServiceTypeRepository serviceRepository;
	@Mock
	private SlotRepository slotRepository;
	@Mock
	private BookingRepository bookingRepository;

	private CatalogService service;

	@BeforeEach
	void setUp() {
		service = new CatalogService(serviceRepository, slotRepository, bookingRepository,
				new CatalogMapper(), Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void shouldReturnOnlyActiveServices() {
		ServiceType active = new ServiceType("Active service", null, "Africa/Casablanca");
		when(serviceRepository.findAllByActiveTrueOrderByNameAsc()).thenReturn(List.of(active));

		assertThat(service.listActiveServices()).singleElement()
				.satisfies(response -> {
					assertThat(response.name()).isEqualTo("Active service");
					assertThat(response.timezone()).isEqualTo("Africa/Casablanca");
				});
	}

	@Test
	void shouldPassServiceZoneTimeToAvailabilityQuery() {
		ServiceType serviceType = new ServiceType("Service", null, "Africa/Casablanca");
		Slot slot = new Slot(serviceType, DAY, START, START.plusMinutes(30));
		when(serviceRepository.findById(1L)).thenReturn(Optional.of(serviceType));
		when(slotRepository.findAvailableSlots(anyLong(), any(), any())).thenReturn(List.of(slot));

		assertThat(service.listAvailableSlots(1L, DAY)).singleElement()
				.satisfies(response -> assertThat(response.startTime()).isEqualTo(START));

		ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
		verify(slotRepository).findAvailableSlots(eq(1L), eq(DAY), now.capture());
		assertThat(now.getValue()).isEqualTo(LocalDateTime.of(2026, 7, 15, 11, 0));
	}

	@Test
	void shouldRejectUnknownAndInactiveServicesWhenListingSlots() {
		when(serviceRepository.findById(1L)).thenReturn(Optional.empty());
		assertThatThrownBy(() -> service.listAvailableSlots(1L, DAY))
				.isInstanceOfSatisfying(ApiException.class, exception -> {
					assertThat(exception.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(exception.getCode()).isEqualTo(ErrorCode.SERVICE_NOT_FOUND);
				});

		ServiceType inactive = new ServiceType("Inactive", null, "Africa/Casablanca");
		inactive.deactivate();
		when(serviceRepository.findById(2L)).thenReturn(Optional.of(inactive));
		assertThatThrownBy(() -> service.listAvailableSlots(2L, DAY))
				.isInstanceOf(ApiException.class);
	}

	@Test
	void shouldReturnSlotDetailForAFreeFutureSlot() {
		ServiceType serviceType = new ServiceType("Service", "Description", "Africa/Casablanca");
		Slot slot = new Slot(serviceType, DAY, START, START.plusMinutes(30));
		when(slotRepository.findById(5L)).thenReturn(Optional.of(slot));
		when(bookingRepository.existsBySlotIdAndStatus(5L, ma.fpl.rdv.entity.BookingStatus.CONFIRMED))
				.thenReturn(false);

		SlotDetailResponse detail = service.findSlotDetail(5L);

		assertThat(detail.serviceId()).isEqualTo(serviceType.getId());
		assertThat(detail.serviceName()).isEqualTo("Service");
		assertThat(detail.timezone()).isEqualTo("Africa/Casablanca");
		assertThat(detail.date()).isEqualTo(DAY);
	}

	@Test
	void shouldReturnNotFoundForMissingInactiveBookedOrPastSlotDetail() {
		when(slotRepository.findById(1L)).thenReturn(Optional.empty());
		assertNotFound(() -> service.findSlotDetail(1L));

		ServiceType serviceType = new ServiceType("Service", null, "Africa/Casablanca");
		Slot inactive = new Slot(serviceType, DAY, START, START.plusMinutes(30));
		inactive.deactivate();
		when(slotRepository.findById(2L)).thenReturn(Optional.of(inactive));
		assertNotFound(() -> service.findSlotDetail(2L));

		ServiceType inactiveService = new ServiceType("Inactive service", null, "Africa/Casablanca");
		inactiveService.deactivate();
		Slot ofInactiveService = new Slot(inactiveService, DAY, START, START.plusMinutes(30));
		when(slotRepository.findById(3L)).thenReturn(Optional.of(ofInactiveService));
		assertNotFound(() -> service.findSlotDetail(3L));

		Slot booked = new Slot(serviceType, DAY, START, START.plusMinutes(30));
		when(slotRepository.findById(4L)).thenReturn(Optional.of(booked));
		when(bookingRepository.existsBySlotIdAndStatus(4L, ma.fpl.rdv.entity.BookingStatus.CONFIRMED))
				.thenReturn(true);
		assertNotFound(() -> service.findSlotDetail(4L));

		Slot past = new Slot(serviceType, LocalDate.of(2020, 1, 1), START, START.plusMinutes(30));
		when(slotRepository.findById(6L)).thenReturn(Optional.of(past));
		when(bookingRepository.existsBySlotIdAndStatus(6L, ma.fpl.rdv.entity.BookingStatus.CONFIRMED))
				.thenReturn(false);
		assertNotFound(() -> service.findSlotDetail(6L));
	}

	private void assertNotFound(Runnable call) {
		assertThatThrownBy(call::run)
				.isInstanceOfSatisfying(ApiException.class, exception -> {
					assertThat(exception.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(exception.getCode()).isEqualTo(ErrorCode.SLOT_NOT_FOUND);
				});
	}

}
