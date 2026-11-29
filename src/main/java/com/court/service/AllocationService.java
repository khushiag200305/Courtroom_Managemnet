package com.court.service;

import com.court.dao.AllocationDao;
import com.court.dao.AuditLogDao;
import com.court.dao.CourtroomDao;
import com.court.dao.UserDao;
import com.court.dao.impl.AllocationDaoImpl;
import com.court.dao.impl.AuditLogDaoImpl;
import com.court.dao.impl.CourtroomDaoImpl;
import com.court.dao.impl.UserDaoImpl;
import com.court.exception.ValidationException;
import com.court.model.Courtroom;
import com.court.model.Judge;
import com.court.model.Role;
import com.court.model.User;
import com.court.util.DBConnection;
import com.court.util.SessionManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * The Registrar decides which judge presides in which courtroom.
 * <p>
 * A courtroom keeps its cases: when a new judge takes over a room, the room's pending cases and
 * upcoming hearings move to that judge, as when a judge is transferred and a successor takes
 * charge of the court. Past hearings and orders keep the judge who actually heard them.
 */
public class AllocationService {

    private static final Logger LOG = Logger.getLogger(AllocationService.class.getName());

    private final UserDao userDao = new UserDaoImpl();
    private final CourtroomDao courtroomDao = new CourtroomDaoImpl();
    private final AllocationDao allocationDao = new AllocationDaoImpl();
    private final AuditLogDao auditLogDao = new AuditLogDaoImpl();

    /** One courtroom on the allocation screen. */
    public record RoomRow(Courtroom room, Judge current, int activeCases, int upcomingHearings) {
        public int workload() {
            return activeCases + upcomingHearings;
        }
    }

    /** Everything the allocation screen needs. */
    public record Overview(List<RoomRow> rooms, List<Judge> judges) {
    }

    public Overview load() {
        List<Judge> judges = new ArrayList<>();
        for (User u : userDao.findByRole(Role.JUDGE)) {
            judges.add((Judge) u);
        }
        judges.sort(Comparator.comparing(Judge::getName, String.CASE_INSENSITIVE_ORDER));

        Map<Integer, Judge> byRoom = new HashMap<>();
        judges.stream().filter(Judge::hasCourtroom).forEach(j -> byRoom.put(j.getCourtroomId(), j));
        Map<Integer, Integer> cases = allocationDao.activeCasesByRoom();
        Map<Integer, Integer> hearings = allocationDao.upcomingHearingsByRoom();

        List<RoomRow> rooms = courtroomDao.findAll().stream()
                .map(r -> new RoomRow(r, byRoom.get(r.getId()), cases.getOrDefault(r.getId(), 0),
                        hearings.getOrDefault(r.getId(), 0)))
                .toList();
        return new Overview(rooms, judges);
    }

    /**
     * Saves a new allocation in one transaction.
     *
     * @param chosen courtroom id -> judge id (null = no judge), in screen order
     * @return one line per courtroom that changed, for the confirmation message
     */
    public List<String> apply(LinkedHashMap<Integer, Integer> chosen) throws ValidationException {
        Overview now = load();
        Map<Integer, Integer> current = new HashMap<>();
        Map<Integer, Integer> workload = new HashMap<>();
        Map<Integer, String> roomNames = new HashMap<>();
        for (RoomRow row : now.rooms()) {
            current.put(row.room().getId(), row.current() == null ? null : row.current().getId());
            workload.put(row.room().getId(), row.workload());
            roomNames.put(row.room().getId(), "Room " + row.room().getRoomNo());
        }
        Map<Integer, Judge> judgesById = new HashMap<>();
        now.judges().forEach(j -> judgesById.put(j.getId(), j));

        AllocationRules.validate(chosen, workload, roomNames);
        List<AllocationRules.Change> changes = AllocationRules.plan(current, chosen);
        if (changes.isEmpty()) {
            throw new ValidationException("Nothing has changed.");
        }
        for (AllocationRules.Change c : changes) {
            Judge to = c.toJudgeId() == null ? null : judgesById.get(c.toJudgeId());
            if (c.toJudgeId() != null && (to == null || !to.isActive())) {
                throw new ValidationException("Only active judges can be given a courtroom.");
            }
        }

        List<String> summary = DBConnection.inTransaction(con -> {
            allocationDao.clearRooms(con, AllocationRules.judgesToClear(changes));
            List<String> lines = new ArrayList<>();
            for (AllocationRules.Change c : changes) {
                String room = roomNames.get(c.roomId());
                String from = c.fromJudgeId() == null ? "no judge" : judgesById.get(c.fromJudgeId()).getName();
                if (c.toJudgeId() == null) {
                    lines.add(room + ": now without a judge (was " + from + ")");
                    continue;
                }
                allocationDao.assign(con, c.toJudgeId(), c.roomId());
                int cases = allocationDao.moveCases(con, c.roomId(), c.toJudgeId());
                int hearings = allocationDao.moveHearings(con, c.roomId(), c.toJudgeId());
                lines.add(room + ": " + judgesById.get(c.toJudgeId()).getName() + " (was " + from + ")"
                        + (cases + hearings > 0 ? " - takes over " + cases + " cases and " + hearings + " hearings" : ""));
            }
            return lines;
        });

        Integer by = SessionManager.isLoggedIn() ? SessionManager.getCurrentUser().getId() : null;
        summary.forEach(line -> auditLogDao.log(by, "COURTROOM_ALLOTTED", line));
        LOG.info("Courtroom allocation changed: " + summary);
        return summary;
    }
}
