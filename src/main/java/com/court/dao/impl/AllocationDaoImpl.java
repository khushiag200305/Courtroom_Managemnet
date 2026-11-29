package com.court.dao.impl;

import com.court.dao.AllocationDao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public class AllocationDaoImpl extends JdbcSupport implements AllocationDao {

    @Override
    public Map<Integer, Integer> activeCasesByRoom() {
        Map<Integer, Integer> counts = new HashMap<>();
        query("""
                SELECT courtroom_id, COUNT(*) AS total FROM cases
                WHERE courtroom_id IS NOT NULL AND status IN ('REGISTERED','PENDING','RESERVED')
                GROUP BY courtroom_id
                """, rs -> counts.put(rs.getInt("courtroom_id"), rs.getInt("total")));
        return counts;
    }

    @Override
    public Map<Integer, Integer> upcomingHearingsByRoom() {
        Map<Integer, Integer> counts = new HashMap<>();
        query("""
                SELECT courtroom_id, COUNT(*) AS total FROM hearings
                WHERE status = 'SCHEDULED' AND hearing_date >= CURDATE()
                GROUP BY courtroom_id
                """, rs -> counts.put(rs.getInt("courtroom_id"), rs.getInt("total")));
        return counts;
    }

    @Override
    public void clearRooms(Connection con, Collection<Integer> judgeIds) throws SQLException {
        for (Integer id : judgeIds) {
            update(con, "UPDATE judges SET courtroom_id = NULL WHERE user_id = ?", id);
        }
    }

    @Override
    public void assign(Connection con, int judgeId, int courtroomId) throws SQLException {
        update(con, "UPDATE judges SET courtroom_id = ? WHERE user_id = ?", courtroomId, judgeId);
    }

    @Override
    public int moveCases(Connection con, int courtroomId, int judgeId) throws SQLException {
        return update(con, """
                UPDATE cases SET judge_id = ?
                WHERE courtroom_id = ? AND status IN ('REGISTERED','PENDING','RESERVED')
                """, judgeId, courtroomId);
    }

    @Override
    public int moveHearings(Connection con, int courtroomId, int judgeId) throws SQLException {
        return update(con, """
                UPDATE hearings SET judge_id = ?
                WHERE courtroom_id = ? AND status = 'SCHEDULED' AND hearing_date >= CURDATE()
                """, judgeId, courtroomId);
    }
}
