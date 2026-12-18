package com.lenshub.repository;

import com.lenshub.model.Rental;
import com.lenshub.model.RentalStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface RentalRepository extends JpaRepository<Rental, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<Rental> findForUpdateById(Long id);

  List<Rental> findAllByOrderByIdAsc();

  List<Rental> findByDeviceIdAndStatusIn(Long deviceId, List<RentalStatus> statuses);
}
