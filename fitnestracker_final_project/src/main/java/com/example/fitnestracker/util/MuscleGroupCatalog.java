package com.example.fitnestracker.util;

import java.util.*;
import java.util.stream.Collectors;

public final class MuscleGroupCatalog {

    private MuscleGroupCatalog() {}

    public static Map<String, List<String>> grouped() {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        groups.put("Brust", List.of(
                "Brust",
                "Obere Brust",
                "Untere Brust",
                "Serratus anterior"
        ));
        groups.put("Schultern", List.of(
                "Schultern",
                "Vordere Schulter (Front Delts)",
                "Seitliche Schulter (Lateral Delts)",
                "Hintere Schulter (Rear Delts)",
                "Rotatorenmanschette"
        ));
        groups.put("Arme", List.of(
                "Arme",
                "Bizeps",
                "Trizeps",
                "Unterarme (Forearms)"
        ));
        groups.put("Rücken", List.of(
                "Rücken",
                "Latissimus (Lats)",
                "Oberer Rücken",
                "Rhomboiden",
                "Trapez (Traps)",
                "Unterer Rücken",
                "Nacken"
        ));
        groups.put("Core", List.of(
                "Core",
                "Bauch (Abs)",
                "Seitliche Bauchmuskeln (Obliques)"
        ));
        groups.put("Beine", List.of(
                "Beine",
                "Gluteus (Glutes)",
                "Gluteus medius/minimus",
                "Quadrizeps (Quads)",
                "Hamstrings",
                "Adduktoren",
                "Waden (Calves)",
                "Tibialis anterior"
        ));
        return groups;
    }

    public static List<String> all() {
        return grouped().values().stream().flatMap(List::stream).toList();
    }

    public static boolean isAllowed(String value) {
        return value != null && all().contains(value.trim());
    }

    public static boolean areAllowed(Collection<String> values) {
        if (values == null) return true;
        for (String v : values) {
            if (!isAllowed(v)) return false;
        }
        return true;
    }

    public static List<String> parseCsv(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
    }

    public static String toCsv(Collection<String> values) {
        if (values == null) return null;
        String csv = values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .collect(Collectors.joining(", "));
        return csv.isBlank() ? null : csv;
    }
}
