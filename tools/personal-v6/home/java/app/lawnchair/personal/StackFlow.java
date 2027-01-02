package app.lawnchair.personal;

import java.util.ArrayList;
import java.util.List;

/** A picker result belongs to exactly one allocation. Never adopt or release a returned ID. */
final class StackFlow {
    static final int LIMIT = 8;
    static final int IDLE = 0, PICK = 601, HOME = 602, BIND = 603, CONFIGURE = 604,
            CHECK_BOUND = 605, CHECK_CONFIGURED = 606;
    enum Result { IGNORE, CANCEL, INVALID, BIND_PROVIDER, VERIFY }
    int id, stage;

    void start(int allocated, int base, List<Integer> members, boolean home) {
        if (stage != IDLE || allocated <= 0 || allocated == base || members.contains(allocated)
                || members.size() >= LIMIT - 1) throw new IllegalStateException("Invalid allocation");
        id = allocated;
        stage = home ? HOME : PICK;
    }

    Result result(int request, boolean ok, int returned, boolean provider, boolean bound) {
        if (id <= 0 || request != stage || request < PICK || request > CONFIGURE) return Result.IGNORE;
        if (!ok) return Result.CANCEL;
        if (returned > 0 && returned != id) return Result.INVALID;
        if ((request == PICK || request == HOME) && provider && !bound) {
            stage = BIND;
            return Result.BIND_PROVIDER;
        }
        if (request == HOME && !bound) return Result.INVALID;
        stage = request == CONFIGURE ? CHECK_CONFIGURED : CHECK_BOUND;
        return Result.VERIFY;
    }

    boolean verify(boolean needsSetup) {
        if (stage == CHECK_BOUND && needsSetup) {
            stage = CONFIGURE;
            return false;
        }
        return stage == CHECK_BOUND || stage == CHECK_CONFIGURED;
    }

    List<Integer> append(int base, List<Integer> current) {
        if ((stage != CHECK_BOUND && stage != CHECK_CONFIGURED) || id <= 0 || id == base
                || current.contains(id) || current.size() >= LIMIT - 1) {
            throw new IllegalStateException("Stack changed during selection");
        }
        List<Integer> next = new ArrayList<>(current);
        next.add(id);
        return next;
    }

    int clear() {
        int previous = id;
        id = 0;
        stage = IDLE;
        return previous;
    }
}
