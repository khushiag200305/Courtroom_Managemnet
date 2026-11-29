package com.court.service;

import com.court.exception.ValidationException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Rules for allotting judges to courtrooms, written without any database so they can be unit-tested.
 * <ul>
 *     <li>Each courtroom has at most one judge at a time.</li>
 *     <li>Each judge presides in at most one courtroom.</li>
 *     <li>A courtroom that still has pending cases or upcoming hearings cannot be left without a judge.</li>
 * </ul>
 * Rooms and judges are identified by their database ids; {@code null} means "no judge".
 */
public final class AllocationRules {

    private AllocationRules() {
    }

    /** One courtroom whose judge changes. {@code from} or {@code to} may be null. */
    public record Change(int roomId, Integer fromJudgeId, Integer toJudgeId) {
    }

    /**
     * Compares the current and the chosen allocation and returns only the rooms that change,
     * in the order the rooms were given (LinkedHashMap keeps that order).
     */
    public static List<Change> plan(Map<Integer, Integer> current, LinkedHashMap<Integer, Integer> chosen) {
        List<Change> changes = new ArrayList<>();
        for (Map.Entry<Integer, Integer> e : chosen.entrySet()) {
            Integer before = current.get(e.getKey());
            if (!Objects.equals(before, e.getValue())) {
                changes.add(new Change(e.getKey(), before, e.getValue()));
            }
        }
        return changes;
    }

    /**
     * Checks a chosen allocation.
     *
     * @param workload room id -> number of pending cases plus upcoming hearings
     * @param roomNames room id -> name used in messages, e.g. "Room 1"
     */
    public static void validate(Map<Integer, Integer> chosen, Map<Integer, Integer> workload,
                                Map<Integer, String> roomNames) throws ValidationException {
        // A HashSet notices a judge chosen for two rooms
        Set<Integer> seen = new HashSet<>();
        for (Integer judge : chosen.values()) {
            if (judge != null && !seen.add(judge)) {
                throw new ValidationException("The same judge is chosen for two courtrooms. A judge can preside in only one.");
            }
        }
        for (Map.Entry<Integer, Integer> e : chosen.entrySet()) {
            if (e.getValue() == null && workload.getOrDefault(e.getKey(), 0) > 0) {
                throw new ValidationException(roomNames.getOrDefault(e.getKey(), "A courtroom")
                        + " still has pending cases or upcoming hearings. Choose a judge to preside there.");
            }
        }
    }

    /** Judges whose courtroom changes (old and new), whose room must be cleared before re-assigning. */
    public static Set<Integer> judgesToClear(List<Change> changes) {
        Set<Integer> judges = new HashSet<>();
        for (Change c : changes) {
            if (c.fromJudgeId() != null) judges.add(c.fromJudgeId());
            if (c.toJudgeId() != null) judges.add(c.toJudgeId());
        }
        return judges;
    }

    /** Builds room -> judge from judge -> room (the way the database stores it). */
    public static Map<Integer, Integer> roomToJudge(Map<Integer, Integer> judgeToRoom) {
        Map<Integer, Integer> result = new HashMap<>();
        judgeToRoom.forEach((judge, room) -> {
            if (room != null) result.put(room, judge);
        });
        return result;
    }
}
