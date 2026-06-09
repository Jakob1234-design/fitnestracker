package com.example.fitnestracker.controller;

import com.example.fitnestracker.entity.User;
import com.example.fitnestracker.service.RestDayService;
import com.example.fitnestracker.service.UserService;
import com.example.fitnestracker.service.WorkoutService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
public class HistoryController {

    private final UserService userService;
    private final WorkoutService workoutService;
    private final RestDayService restDayService;

    public HistoryController(UserService userService,
                             WorkoutService workoutService,
                             RestDayService restDayService) {
        this.userService = userService;
        this.workoutService = workoutService;
        this.restDayService = restDayService;
    }

    @GetMapping("/history")
    public String history(Authentication authentication, Model model, RedirectAttributes redirectAttributes) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }
        try {
            User user = userService.findByUsername(authentication.getName());
            model.addAttribute("workouts", workoutService.getUserWorkouts(user));
            model.addAttribute("restDays", restDayService.getUserRestDays(user));
            model.addAttribute("today", LocalDate.now());
            return "history";
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("dashboardError", "Fehler beim Laden der Historie: " + ex.getMessage());
            return "redirect:/dashboard";
        }
    }

    @PostMapping("/rest-days")
    public String createRestDay(@RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                @RequestParam(required = false) String note,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        try {
            User user = userService.findByUsername(authentication.getName());
            restDayService.createOrUpdateRestDay(user, date, note);
            redirectAttributes.addFlashAttribute("successMessage", "Rest Day wurde gespeichert.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", "Rest Day konnte nicht gespeichert werden: " + ex.getMessage());
        }
        return "redirect:/history";
    }

    @PostMapping("/rest-days/{restDayId}/delete")
    public String deleteRestDay(@PathVariable Long restDayId,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(authentication.getName());
        try {
            restDayService.deleteRestDay(restDayId, user);
            redirectAttributes.addFlashAttribute("successMessage", "Rest Day wurde gelöscht.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/history";
    }
}
