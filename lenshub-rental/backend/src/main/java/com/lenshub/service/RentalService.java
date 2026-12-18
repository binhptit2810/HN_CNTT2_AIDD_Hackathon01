package com.lenshub.service;

import com.lenshub.dto.CreateRentalRequest;
import com.lenshub.dto.RentalDetail;
import com.lenshub.dto.ReturnReport;
import com.lenshub.exception.ApiException;
import com.lenshub.model.Device;
import com.lenshub.model.DeviceCategory;
import com.lenshub.model.ExtensionLog;
import com.lenshub.model.Rental;
import com.lenshub.model.RentalStatus;
import com.lenshub.repository.DeviceRepository;
import com.lenshub.repository.ExtensionLogRepository;
import com.lenshub.repository.RentalRepository;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RentalService {
  public static final int MAX_RENTAL_DAYS = 14;
  private static final int MAX_EXTENSIONS = 2;
  private static final int MAX_EXTENSION_DAYS = 7;
  private static final int FULL_PRICE_DAYS = 3;
  private static final List<RentalStatus> ACTIVE_STATUSES = List.of(RentalStatus.RESERVED, RentalStatus.PICKED_UP);

  private final RentalRepository rentalRepository;
  private final DeviceRepository deviceRepository;
  private final ExtensionLogRepository extensionLogs;
  private final String configuredToday;

  public RentalService(
      RentalRepository rentalRepository,
      DeviceRepository deviceRepository,
      ExtensionLogRepository extensionLogs,
      @Value("${lenshub.today:2026-12-21}") String configuredToday) {
    this.rentalRepository = rentalRepository;
    this.deviceRepository = deviceRepository;
    this.extensionLogs = extensionLogs;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** Both periods include their first and last day. */
  public static boolean periodsOverlap(LocalDate startA, LocalDate endA, LocalDate startB, LocalDate endB) {
    return !startA.isAfter(endB) && !startB.isAfter(endA);
  }

  public List<Device> listDevices() {
    return deviceRepository.findAllByOrderByIdAsc();
  }

  private <T extends Enum<T>> T parseFilter(Class<T> type, String value, String field) {
    if (value == null || value.isEmpty()) {
      return null;
    }
    try {
      return Enum.valueOf(type, value);
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid " + field + " filter");
    }
  }

  private boolean coversDate(Rental rental, LocalDate date) {
    return !date.isBefore(rental.getStartDate()) && !date.isAfter(rental.getEndDate());
  }

  public List<Rental> listRentals(String statusFilter, String categoryFilter, String dateFilter) {
    RentalStatus status = parseFilter(RentalStatus.class, statusFilter, "status");
    DeviceCategory category = parseFilter(DeviceCategory.class, categoryFilter, "category");
    LocalDate date = dateFilter == null || dateFilter.isEmpty() ? null : parseStrictDate(dateFilter, "date");

    return rentalRepository.findAllByOrderByIdAsc().stream()
        .filter(r -> status == null || r.getStatus() == status)
        .filter(r -> category == null || r.getDevice().getCategory() == category)
        .filter(r -> date == null || coversDate(r, date))
        .toList();
  }

  private Rental findForUpdate(Long id) {
    return rentalRepository.findForUpdateById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Rental not found"));
  }

  @Transactional
  public Rental pickUpRental(Long id) {
    Rental rental = findForUpdate(id);
    if (rental.getStatus() != RentalStatus.RESERVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED rentals can be picked up");
    }
    if (!coversDate(rental, getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Pick-up is only allowed during the rental period");
    }
    rental.setStatus(RentalStatus.PICKED_UP);
    return rentalRepository.save(rental);
  }

  @Transactional(readOnly = true)
  public RentalDetail getRentalDetail(Long id) {
    Rental rental = rentalRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Rental not found"));
    return new RentalDetail(rental, extensionLogs.findByRentalIdOrderByIdAsc(id), null);
  }

  @Transactional
  public RentalDetail extendRental(Long id, String rawNewEndDate) {
    Rental rental = findForUpdate(id);
    if (!ACTIVE_STATUSES.contains(rental.getStatus())) {
      throw new ApiException(HttpStatus.CONFLICT, "Only active rentals can be extended");
    }
    LocalDate oldEndDate = rental.getEndDate();
    LocalDate newEndDate = parseStrictDate(rawNewEndDate, "newEndDate");
    long days = ChronoUnit.DAYS.between(oldEndDate, newEndDate);
    if (days < 1 || days > MAX_EXTENSION_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Extend by 1 to 7 days");
    }
    LocalDate today = getToday();
    if (oldEndDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Rental is overdue");
    }
    if (rental.getExtensionCount() >= MAX_EXTENSIONS) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum of 2 extensions reached");
    }
    Device device = rental.getDevice();
    if (hasConflict(device.getId(), oldEndDate.plusDays(1), newEndDate, id)) {
      throw new ApiException(HttpStatus.CONFLICT, "Device is booked during the extension");
    }

    int fullDays = Math.min((int) days, FULL_PRICE_DAYS);
    long fee = Math.round(device.getDailyRate() * (fullDays + (days - fullDays) * 0.8));
    long total = rental.getExtensionFee() + fee;
    if (total > Integer.MAX_VALUE) {
      throw new ApiException(HttpStatus.CONFLICT, "Extension fee exceeds the storage limit");
    }
    rental.setEndDate(newEndDate);
    rental.setExtensionCount(rental.getExtensionCount() + 1);
    rental.setExtensionFee((int) total);
    rentalRepository.save(rental);
    extensionLogs.save(new ExtensionLog(rental, oldEndDate, newEndDate, (int) days, (int) fee, today));
    return new RentalDetail(rental, extensionLogs.findByRentalIdOrderByIdAsc(id), (int) fee);
  }

  public ReturnReport getReturnReport(String from, String to) {
    LocalDate fromDate = parseStrictDate(from, "from");
    LocalDate toDate = parseStrictDate(to, "to");
    if (fromDate.isAfter(toDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from must not be after to");
    }
    return rentalRepository.getReturnReport(fromDate, toDate);
  }

  @Transactional
  public Rental returnRental(Long id, int damageFee) {
    Rental rental = findForUpdate(id);
    if (rental.getStatus() != RentalStatus.PICKED_UP) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PICKED_UP rentals can be returned");
    }
    if (damageFee < 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "damageFee must be a non-negative integer");
    }

    // Early returns keep the agreed end date, rental fee and any extension fees.
    LocalDate today = getToday();
    long daysLate = Math.max(0, ChronoUnit.DAYS.between(rental.getEndDate(), today));
    double billableDays = Math.min(daysLate, 2) * 0.5 + Math.max(0, daysLate - 2);
    long penalty = Math.round(billableDays * rental.getDevice().getDailyRate());
    int lateFee = (int) Math.min(rental.getDeposit(), penalty);
    int balance = rental.getDeposit() - lateFee - damageFee;

    rental.setLateFee(lateFee);
    rental.setDamageFee(damageFee);
    rental.setRefundAmount(Math.max(0, balance));
    rental.setExtraCharge(Math.max(0, -balance));
    rental.setReturnedDate(today);
    rental.setStatus(RentalStatus.RETURNED);
    return rentalRepository.save(rental);
  }

  private boolean hasConflict(Long deviceId, LocalDate start, LocalDate end, Long excludedId) {
    return rentalRepository.findByDeviceIdAndStatusIn(deviceId, ACTIVE_STATUSES).stream()
        .filter(other -> excludedId == null || !excludedId.equals(other.getId()))
        .anyMatch(other -> periodsOverlap(start, end, other.getStartDate(), other.getEndDate()));
  }

  public Rental createRental(CreateRentalRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getDeviceId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "deviceId is required");
    }
    Device device = deviceRepository.findById(request.getDeviceId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Device not found"));
    LocalDate startDate = parseStrictDate(request.getStartDate(), "startDate");
    LocalDate endDate = parseStrictDate(request.getEndDate(), "endDate");
    if (startDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startDate cannot be in the past");
    }
    if (endDate.isBefore(startDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
    }
    long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
    if (days > MAX_RENTAL_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A rental lasts at most 14 days");
    }
    if (hasConflict(device.getId(), startDate, endDate, null)) {
      throw new ApiException(HttpStatus.CONFLICT, "Device is already rented in this period");
    }

    Rental rental = new Rental();
    rental.setDevice(device);
    rental.setCustomerName(request.getCustomerName().trim());
    rental.setStartDate(startDate);
    rental.setEndDate(endDate);
    rental.setRentalFee((int) days * device.getDailyRate());
    rental.setDeposit(device.getDeposit());
    rental.setStatus(RentalStatus.RESERVED);
    return rentalRepository.save(rental);
  }
}
