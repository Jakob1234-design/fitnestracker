package com.example.fitnestracker.service;

import com.example.fitnestracker.entity.RestDay;
import com.example.fitnestracker.entity.User;
import com.example.fitnestracker.repository.RestDayRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class RestDayService {

    private final RestDayRepository restDayRepository;

    public RestDayService(RestDayRepository restDayRepository) {
        this.restDayRepository = restDayRepository;
    }

    public List<RestDay> getUserRestDays(User user) {
        return restDayRepository.findByUserOrderByDateDesc(user);
    }

    public RestDay createOrUpdateRestDay(User user, LocalDate date, String note) {
        RestDay restDay = restDayRepository.findByUserAndDate(user, date).orElseGet(RestDay::new);
        restDay.setUser(user);
        restDay.setDate(date);
        restDay.setNote(note == null || note.isBlank() ? null : note.trim());
        return restDayRepository.save(restDay);
    }

    public void deleteRestDay(Long restDayId, User user) {
        RestDay restDay = restDayRepository.findByIdAndUserUsername(restDayId, user.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("Rest Day wurde nicht gefunden oder gehört nicht dir."));
        restDayRepository.delete(restDay);
    }
}
