package com.court.service;

import com.court.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AllocationRulesTest {

    private static final Map<Integer, String> NAMES = Map.of(1, "Room 1", 2, "Room 2", 3, "Room 3");

    /** room -> judge, keeping the room order. Use null for "no judge". */
    private static LinkedHashMap<Integer, Integer> rooms(Integer r1, Integer r2, Integer r3) {
        LinkedHashMap<Integer, Integer> m = new LinkedHashMap<>();
        m.put(1, r1);
        m.put(2, r2);
        m.put(3, r3);
        return m;
    }

    @Test
    void swappingTwoJudgesChangesBothRooms() {
        List<AllocationRules.Change> changes = AllocationRules.plan(rooms(10, 20, null), rooms(20, 10, null));
        assertEquals(List.of(new AllocationRules.Change(1, 10, 20), new AllocationRules.Change(2, 20, 10)), changes);
        assertEquals(Set.of(10, 20), AllocationRules.judgesToClear(changes));
    }

    @Test
    void unchangedRoomsAreLeftOut() {
        assertTrue(AllocationRules.plan(rooms(10, 20, 30), rooms(10, 20, 30)).isEmpty());
    }

    @Test
    void judgeFromThePoolCanTakeAnEmptyRoom() {
        List<AllocationRules.Change> changes = AllocationRules.plan(rooms(10, 20, null), rooms(10, 20, 40));
        assertEquals(List.of(new AllocationRules.Change(3, null, 40)), changes);
    }

    @Test
    void sameJudgeInTwoRoomsIsRejected() {
        assertThrows(ValidationException.class,
                () -> AllocationRules.validate(rooms(10, 10, null), Map.of(), NAMES));
    }

    @Test
    void roomWithPendingWorkCannotBeLeftEmpty() {
        Map<Integer, Integer> workload = new HashMap<>(Map.of(1, 9, 2, 0, 3, 0));
        ValidationException e = assertThrows(ValidationException.class,
                () -> AllocationRules.validate(rooms(null, 20, null), workload, NAMES));
        assertTrue(e.getMessage().startsWith("Room 1"));
    }

    @Test
    void emptyRoomWithNoWorkIsFine() throws ValidationException {
        AllocationRules.validate(rooms(10, null, 30), Map.of(1, 5, 2, 0, 3, 2), NAMES);   // no exception
    }
}
