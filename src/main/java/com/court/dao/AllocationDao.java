package com.court.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collection;
import java.util.Map;

/**
 * Database work for allotting judges to courtrooms. The write methods run inside one
 * transaction started by {@code AllocationService}.
 */
public interface AllocationDao {

    /** Courtroom id -> pending (registered, pending or reserved) cases in that room. */
    Map<Integer, Integer> activeCasesByRoom();

    /** Courtroom id -> scheduled hearings from today onwards in that room. */
    Map<Integer, Integer> upcomingHearingsByRoom();

    /** Removes the courtroom from these judges (done first, so swaps never break the UNIQUE rule). */
    void clearRooms(Connection con, Collection<Integer> judgeIds) throws SQLException;

    void assign(Connection con, int judgeId, int courtroomId) throws SQLException;

    /** Gives the room's pending cases to its new judge; returns how many moved. */
    int moveCases(Connection con, int courtroomId, int judgeId) throws SQLException;

    /** Gives the room's scheduled hearings from today onwards to its new judge; returns how many moved. */
    int moveHearings(Connection con, int courtroomId, int judgeId) throws SQLException;
}
