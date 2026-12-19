package net.throwndiscs.dome;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Клиентская память о попаданиях в купола: по ней рендер рисует волны по сфере.
 * Класс намеренно не использует клиентских классов Minecraft, чтобы его можно было
 * безопасно упоминать из общего кода регистрации пакетов (в том числе на выделенном сервере).
 */
public final class ClientDomeState {
    /** Сколько тиков живёт волна от попадания. */
    public static final int HIT_TICKS = 24;

    public static final class Hit {
        public final float x, y, z;   // единичный вектор от центра купола к точке удара
        public final long startTick;

        Hit(float x, float y, float z, long startTick) {
            this.x = x; this.y = y; this.z = z; this.startTick = startTick;
        }
    }

    private static final Map<Integer, List<Hit>> HITS = new HashMap<>();

    private ClientDomeState() {}

    public static void addHit(int entityId, float x, float y, float z, long gameTime) {
        List<Hit> list = HITS.computeIfAbsent(entityId, k -> new ArrayList<>());
        list.removeIf(h -> gameTime - h.startTick > HIT_TICKS);
        if (list.size() >= 8) list.remove(0);
        list.add(new Hit(x, y, z, gameTime));
    }

    /** Актуальные попадания для сущности (пустой список, если их нет). */
    public static List<Hit> hits(int entityId) {
        List<Hit> list = HITS.get(entityId);
        return list == null ? List.of() : list;
    }

    /** Время последнего попадания (для общей вспышки купола) или Long.MIN_VALUE. */
    public static long lastHit(int entityId) {
        long last = Long.MIN_VALUE;
        for (Hit h : hits(entityId)) last = Math.max(last, h.startTick);
        return last;
    }

    public static void clear() {
        HITS.clear();
    }
}
