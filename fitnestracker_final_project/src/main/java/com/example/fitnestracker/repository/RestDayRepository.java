package com.example.fitnestracker.repository;

import com.example.fitnestracker.entity.RestDay;
import com.example.fitnestracker.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RestDayRepository extends JpaRepository<RestDay, Long> {
    List<RestDay> findByUserOrderByDateDesc(User user);
    Optional<RestDay> findByUserAndDate(User user, LocalDate date);
    Optional<RestDay> findByIdAndUserUsername(Long id, String username);
    boolean existsByUserAndDate(User user, LocalDate date);
}
