package com.lenshub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.lenshub.exception.ApiException;
import com.lenshub.model.Device;
import com.lenshub.model.DeviceCategory;
import com.lenshub.model.Rental;
import com.lenshub.model.RentalStatus;
import com.lenshub.repository.DeviceRepository;
import com.lenshub.repository.ExtensionLogRepository;
import com.lenshub.repository.RentalRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

class RentalServiceTest {
  private final RentalRepository rentals = mock(RentalRepository.class);

  private RentalService service(String today) {
    return new RentalService(rentals, mock(DeviceRepository.class), mock(ExtensionLogRepository.class), today);
  }

  private Rental rental(DeviceCategory category, RentalStatus status) {
    Device device = new Device();
    device.setCategory(category);
    Rental rental = new Rental();
    rental.setDevice(device);
    rental.setStatus(status);
    rental.setStartDate(LocalDate.of(2027, 2, 27));
    rental.setEndDate(LocalDate.of(2027, 3, 1));
    return rental;
  }

  @Test
  void combinesAllFiltersAndIncludesEndDate() {
    Rental match = rental(DeviceCategory.CAMERA, RentalStatus.PICKED_UP);
    Rental expired = rental(DeviceCategory.CAMERA, RentalStatus.PICKED_UP);
    expired.setEndDate(LocalDate.of(2027, 2, 28));
    Rental cancelled = rental(DeviceCategory.CAMERA, RentalStatus.CANCELLED);
    Rental lens = rental(DeviceCategory.LENS, RentalStatus.PICKED_UP);
    when(rentals.findAllByOrderByIdAsc()).thenReturn(List.of(expired, match, cancelled, lens));

    RentalService service = service("2027-02-27");
    assertEquals(List.of(match), service.listRentals("PICKED_UP", "CAMERA", "2027-03-01"));
    assertEquals(List.of(match, cancelled, lens), service.listRentals(null, null, "2027-03-01"));
    assertTrue(service.listRentals(null, null, "2027-02-26").isEmpty());
  }

  @ParameterizedTest
  @ValueSource(strings = {"2027-02-29", "2027-13-01", "2027-3-01"})
  void rejectsInvalidDates(String date) {
    ApiException error = assertThrows(ApiException.class,
        () -> service("2027-03-01").listRentals(null, null, date));
    assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
  }

  @Test
  void rejectsUnknownCategory() {
    ApiException error = assertThrows(ApiException.class,
        () -> service("2027-03-01").listRentals(null, "TRIPOD", null));
    assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
  }

  @ParameterizedTest
  @ValueSource(strings = {"2027-02-27", "2027-02-28", "2027-03-01"})
  void allowsOnePickupWithinPeriod(String today) {
    Rental rental = rental(DeviceCategory.LENS, RentalStatus.RESERVED);
    when(rentals.findForUpdateById(42L)).thenReturn(Optional.of(rental));
    when(rentals.save(rental)).thenReturn(rental);
    RentalService service = service(today);

    assertEquals(RentalStatus.PICKED_UP, service.pickUpRental(42L).getStatus());
    ApiException error = assertThrows(ApiException.class, () -> service.pickUpRental(42L));
    assertEquals(HttpStatus.CONFLICT, error.getStatus());
    verify(rentals).save(rental);
  }

  @ParameterizedTest
  @ValueSource(strings = {"2027-02-26", "2027-03-02"})
  void rejectsEarlyAndLatePickupWithoutChangingRental(String today) {
    Rental rental = rental(DeviceCategory.LENS, RentalStatus.RESERVED);
    when(rentals.findForUpdateById(42L)).thenReturn(Optional.of(rental));
    ApiException error = assertThrows(ApiException.class, () -> service(today).pickUpRental(42L));
    assertEquals(HttpStatus.CONFLICT, error.getStatus());
    assertEquals(RentalStatus.RESERVED, rental.getStatus());
    verify(rentals, never()).save(any());
  }

  @Test
  void rejectsMissingRental() {
    ApiException error = assertThrows(ApiException.class, () -> service("2027-02-28").pickUpRental(42L));
    assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
  }
}
