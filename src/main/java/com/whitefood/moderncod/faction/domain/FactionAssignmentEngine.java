package com.whitefood.moderncod.faction.domain;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.IntUnaryOperator;

import static com.whitefood.moderncod.faction.domain.FactionAssignmentMode.AUTO;
import static com.whitefood.moderncod.faction.domain.FactionAssignmentMode.FORCED;
import static com.whitefood.moderncod.faction.domain.FactionId.SPECIAL_OPERATIONS;
import static com.whitefood.moderncod.faction.domain.FactionId.TACTICAL_CORE;
import static com.whitefood.moderncod.faction.domain.FactionMemberState.*;

/** Single-threaded. A new engine starts with no online players, regardless of the saved states. */
public final class FactionAssignmentEngine {
   public static final int WAIT_TICKS = 40;
   public static final int MAX_CAPACITY = 32;
   public enum Result { CHANGED, UNKNOWN_PLAYER, UNCHANGED, FULL }

   private final Map<UUID, FactionRecord> records = new HashMap<>();
   private final Set<UUID> online = new HashSet<>();
   private final Map<UUID, Long> deadlines = new LinkedHashMap<>();
   // Keep login order even when two players submit their first preferences in the opposite order.
   private final Map<Long, UUID> waiting = new TreeMap<>();
   private final IntUnaryOperator random;
   private int capacity;
   private long sequence;

   public FactionAssignmentEngine(int capacity, IntUnaryOperator random, Collection<FactionRecord> saved) {
      this.random = random;
      resize(capacity);
      for (FactionRecord record : saved) {
         records.put(record.uuid(), record);
         sequence = Math.max(sequence, record.sequence());
      }
   }

   public Collection<FactionRecord> records() {
      return Collections.unmodifiableCollection(records.values());
   }

   public FactionRecord record(UUID id) {
      return records.get(id);
   }

   public boolean online(UUID id) {
      return online.contains(id);
   }

   public FactionId activeFaction(UUID id) {
      FactionRecord record = records.get(id);
      return online.contains(id) && record.state() == ACTIVE ? record.savedFaction() : null;
   }

   public int count(FactionId faction) {
      int count = 0;
      for (UUID id : online) {
         if (activeFaction(id) == faction) count++;
      }
      return count;
   }

   public int capacity() {
      return capacity;
   }

   public void resize(int capacity) {
      if (capacity < 1 || capacity > MAX_CAPACITY) throw new IllegalArgumentException("Invalid capacity");
      this.capacity = capacity;
      fillSlots();
   }

   public void login(UUID id, String name, long now, long tick) {
      if (!online.add(id)) return;
      FactionRecord old = records.get(id);
      if (old == null || old.state() == PENDING) {
         records.put(id, new FactionRecord(id, name, FactionPreference.NONE, null, AUTO, PENDING, now, ++sequence));
         deadlines.put(id, tick + WAIT_TICKS);
         return;
      }
      boolean suspended = old.mode() == FactionAssignmentMode.SUSPENDED;
      records.put(id, new FactionRecord(id, name, old.preference(), old.savedFaction(), old.mode(),
         suspended ? SUSPENDED : QUEUED, now, ++sequence));
      if (!suspended) {
         waiting.put(records.get(id).sequence(), id);
         fillSlots();
      }
   }

   public void logout(UUID id) {
      if (!online.remove(id)) return;
      deadlines.remove(id);
      waiting.remove(records.get(id).sequence());
      fillSlots();
   }

   public boolean expire(long tick) {
      boolean changed = false;
      var iterator = deadlines.entrySet().iterator();
      while (iterator.hasNext()) {
         var entry = iterator.next();
         if (entry.getValue() > tick) break;
         queue(records.get(entry.getKey()));
         iterator.remove();
         changed = true;
      }
      if (changed) fillSlots();
      return changed;
   }

   public boolean prefer(UUID id, FactionPreference preference) {
      if (!online.contains(id)) return false;
      FactionRecord old = records.get(id);
      if (old.preference() == preference && old.state() != PENDING) return false;
      FactionRecord updated = new FactionRecord(id, old.name(), preference, old.savedFaction(), old.mode(),
         old.state(), old.lastSeen(), old.sequence());
      if (deadlines.remove(id) != null) {
         queue(updated);
         fillSlots();
      } else {
         records.put(id, updated);
      }
      return true;
   }

   public Result manage(UUID id, FactionAssignmentMode mode, FactionId target) {
      FactionRecord old = records.get(id);
      if (old == null) return Result.UNKNOWN_PLAYER;
      if ((mode == FORCED) != (target != null)) throw new IllegalArgumentException("Invalid target");
      if (old.mode() == mode && (mode != FORCED || target == old.savedFaction())) return Result.UNCHANGED;
      if (mode == FORCED && target != activeFaction(id) && count(target) >= capacity) return Result.FULL;

      deadlines.remove(id);
      waiting.remove(old.sequence());
      FactionMemberState state = switch (mode) {
         case SUSPENDED -> SUSPENDED;
         case FORCED -> online(id) ? ACTIVE : QUEUED;
         case AUTO -> QUEUED;
      };
      records.put(id, old.assigned(target, mode, state, ++sequence));
      if (mode == AUTO && online(id)) waiting.put(records.get(id).sequence(), id);
      fillSlots();
      return Result.CHANGED;
   }

   private void queue(FactionRecord record) {
      records.put(record.uuid(), record.assigned(null, AUTO, QUEUED, record.sequence()));
      waiting.put(record.sequence(), record.uuid());
   }

   private void fillSlots() {
      if (waiting.isEmpty()) return;
      int special = count(SPECIAL_OPERATIONS);
      int tactical = count(TACTICAL_CORE);
      var iterator = waiting.values().iterator();
      while (iterator.hasNext() && (special < capacity || tactical < capacity)) {
         FactionRecord record = records.get(iterator.next());
         FactionId faction = choose(record, special, tactical);
         // A forced player waiting for a full faction cannot block the other faction's queue.
         if (faction == null) continue;
         iterator.remove();
         records.put(record.uuid(), record.assigned(faction, record.mode(), ACTIVE, ++sequence));
         if (faction == SPECIAL_OPERATIONS) special++;
         else tactical++;
      }
   }

   private FactionId choose(FactionRecord record, int special, int tactical) {
      boolean canRestore = record.savedFaction() != null
         && (record.savedFaction() == SPECIAL_OPERATIONS ? special : tactical) < capacity;
      if (record.mode() == FORCED) return canRestore ? record.savedFaction() : null;
      if (special > capacity || tactical > capacity) return null;
      if (canRestore) return record.savedFaction();
      if (special != tactical) return special < tactical ? SPECIAL_OPERATIONS : TACTICAL_CORE;
      FactionId preferred = record.preference().target;
      if (preferred == null) return random.applyAsInt(2) == 0 ? SPECIAL_OPERATIONS : TACTICAL_CORE;
      if (random.applyAsInt(4) < 3) return preferred;
      return preferred == SPECIAL_OPERATIONS ? TACTICAL_CORE : SPECIAL_OPERATIONS;
   }
}
