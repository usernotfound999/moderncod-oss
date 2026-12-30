import com.whitefood.moderncod.faction.domain.*;
import com.whitefood.moderncod.client.faction.ClientFactionState;
import com.whitefood.moderncod.client.faction.FactionMarker;
import java.util.List;
import java.util.UUID;

import static com.whitefood.moderncod.faction.domain.FactionAssignmentEngine.Result.*;
import static com.whitefood.moderncod.faction.domain.FactionAssignmentMode.*;
import static com.whitefood.moderncod.faction.domain.FactionId.*;

/** Run after compileJava: java -cp build/classes/java/main tools/CheckFactions.java */
public final class CheckFactions {
   private static UUID id(int i) {
      return new UUID(0, i);
   }

   private static void check(boolean ok, String message) {
      if (!ok) throw new AssertionError(message);
   }

   private static FactionAssignmentEngine populate(int capacity, int count, int roll) {
      var engine = new FactionAssignmentEngine(capacity, bound -> roll % bound, List.of());
      for (int i = 1; i <= count; i++) {
         engine.login(id(i), "player" + i, 0, 0);
         engine.prefer(id(i), FactionPreference.NONE);
      }
      return engine;
   }

   public static void main(String[] args) {
      for (int roll = 0; roll < 4; roll++) {
         for (var preference : FactionPreference.values()) {
            var e = populate(6, 6, roll);
            check(e.count(SPECIAL_OPERATIONS) == 3 && e.count(TACTICAL_CORE) == 3, "3:3");
            e.login(id(7), "seven", 0, 0);
            e.prefer(id(7), preference);
            check(preference.target == null ? e.activeFaction(id(7)) == (roll % 2 == 0 ? SPECIAL_OPERATIONS : TACTICAL_CORE)
               : (e.activeFaction(id(7)) == preference.target) == (roll < 3), "weight " + preference + roll);
         }
      }
      for (int n : new int[]{7, 11}) {
         var e = populate(6, n, 0);
         e.login(id(15), "last", 1, 1);
         e.prefer(id(15), FactionPreference.SPECIAL_OPERATIONS);
         check(e.activeFaction(id(15)) == TACTICAL_CORE, "minority " + n);
         check(!e.prefer(id(15), FactionPreference.SPECIAL_OPERATIONS), "duplicate");
         e.prefer(id(15), FactionPreference.NONE);
         check(e.activeFaction(id(15)) == TACTICAL_CORE, "late preference");
      }
      for (int capacity : new int[]{1, 2, 6, 32}) {
         int last = capacity * 2;
         var e = populate(capacity, last + 2, 0);
         check(e.activeFaction(id(last + 1)) == null && e.record(id(last + 1)).state() == FactionMemberState.QUEUED, "full");
         check(e.manage(id(1), FORCED, TACTICAL_CORE) == FULL && e.activeFaction(id(1)) == SPECIAL_OPERATIONS, "atomic set");
         e.logout(id(1));
         check(e.activeFaction(id(last + 1)) == SPECIAL_OPERATIONS && e.activeFaction(id(last + 2)) == null, "FIFO");
         e.login(id(1), "one", 1, 10);
         e.logout(id(2));
         check(e.activeFaction(id(last + 2)) == TACTICAL_CORE && e.activeFaction(id(1)) == null, "rejoin behind queue");
      }
      var e = populate(2, 4, 0);
      var ordered = populate(1, 2, 0);
      ordered.login(id(3), "three", 1, 1);
      ordered.login(id(4), "four", 2, 2);
      ordered.prefer(id(4), FactionPreference.SPECIAL_OPERATIONS);
      ordered.expire(41);
      ordered.logout(id(1));
      check(ordered.activeFaction(id(3)) == SPECIAL_OPERATIONS, "queue uses arrival order across preference delays");
      e.resize(1);
      e.logout(id(2));
      e.logout(id(4));
      e.login(id(5), "five", 0, 10);
      check(!e.expire(49) && e.expire(50) && !e.expire(51), "40 tick deadline");
      check(e.activeFaction(id(5)) == null && e.count(SPECIAL_OPERATIONS) == 2, "shrink");
      e.resize(2);
      check(e.activeFaction(id(5)) == TACTICAL_CORE, "expand");
      check(e.manage(id(1), FORCED, SPECIAL_OPERATIONS) == CHANGED, "lock in place");
      check(e.manage(id(1), FORCED, SPECIAL_OPERATIONS) == UNCHANGED, "duplicate lock");
      e.logout(id(1));
      e.login(id(6), "six", 1, 60);
      e.manage(id(6), FORCED, SPECIAL_OPERATIONS);
      e.login(id(1), "one", 2, 61);
      check(e.activeFaction(id(1)) == null, "forced wait");
      e.login(id(7), "seven", 3, 62);
      e.expire(105);
      check(e.activeFaction(id(7)) == TACTICAL_CORE, "unblocked other side");
      e.manage(id(6), SUSPENDED, null);
      check(e.activeFaction(id(1)) == SPECIAL_OPERATIONS, "forced refill");
      var restarted = new FactionAssignmentEngine(2, bound -> 0, e.records());
      check(restarted.count(SPECIAL_OPERATIONS) == 0, "no phantom slots");
      restarted.login(id(6), "six", 10, 0);
      restarted.prefer(id(6), FactionPreference.TACTICAL_CORE);
      restarted.expire(100);
      check(restarted.activeFaction(id(6)) == null && restarted.manage(id(6), SUSPENDED, null) == UNCHANGED, "suspension");
      check(restarted.manage(id(6), AUTO, null) == CHANGED && restarted.activeFaction(id(6)) == TACTICAL_CORE, "auto");
      restarted.login(id(1), "one", 11, 100);
      restarted.login(id(5), "five", 12, 101);
      check(restarted.activeFaction(id(5)) == TACTICAL_CORE, "restore without reroll");
      restarted.logout(id(5));
      check(restarted.manage(id(5), FORCED, SPECIAL_OPERATIONS) == CHANGED && restarted.count(SPECIAL_OPERATIONS) == 1, "offline");
      restarted.login(id(5), "five", 15, 200);
      check(restarted.activeFaction(id(5)) == SPECIAL_OPERATIONS, "offline assignment");
      snapshots();
      clientPreferences();
      markerAppearance();
      for (var viewer : FactionId.values()) {
         FactionId enemy = viewer == SPECIAL_OPERATIONS ? TACTICAL_CORE : SPECIAL_OPERATIONS;
         check(FactionMarker.select(viewer, viewer, false) == FactionMarker.ALLY_DOT, "friendly dot");
         check(FactionMarker.select(viewer, viewer, true) == FactionMarker.ALLY_NAME, "blue name");
         check(FactionMarker.select(viewer, enemy, false) == FactionMarker.HIDDEN, "hidden enemy");
         check(FactionMarker.select(viewer, enemy, true) == FactionMarker.ENEMY_NAME, "red name");
         check(FactionMarker.select(viewer, null, true) == FactionMarker.HIDDEN, "unknown target");
         check(FactionMarker.select(null, viewer, true) == FactionMarker.HIDDEN, "unknown viewer");
      }
      System.out.println("OK: assignment, deadlines, queue, resize, reconnect, OP actions, snapshots, client preference sync and markers");
   }

   private static void clientPreferences() {
      String world = "minecraft:overworld";
      for (var choice : FactionPreference.values()) {
         var server = populate(6, 0, 0);
         server.login(id(1), "one", 0, 0);
         var client = new ClientFactionState();
         check(!client.shouldSubmit(choice), "wait for first valid snapshot");
         client.accept(FactionSnapshot.create(server, id(1), 1, world, List.of()), world);
         check(!client.shouldSubmit(null), "unconfigured client must not send NONE");
         check(client.shouldSubmit(choice), "send saved choice, including NONE");
         server.prefer(id(1), choice);
         check(server.activeFaction(id(1)) != null && !server.expire(40), "preference resolves pending state");
         check(!client.shouldSubmit(choice), "save and config reload send once");
         client.resetView();
         client.accept(FactionSnapshot.create(server, id(1), 2, world, List.of()), world);
         check(!client.shouldSubmit(choice), "respawn does not resubmit");
         var other = choice == FactionPreference.NONE ? FactionPreference.TACTICAL_CORE : FactionPreference.NONE;
         check(client.shouldSubmit(other) && client.shouldSubmit(choice), "edits before a server acknowledgement");
         client = new ClientFactionState();
         client.accept(FactionSnapshot.create(server, id(1), 1, world, List.of()), world);
         check(client.shouldSubmit(other), "sync a changed preference on a returning connection");
      }
   }

   private static void markerAppearance() {
      for (var marker : List.of(FactionMarker.ALLY_DOT, FactionMarker.ALLY_NAME, FactionMarker.ENEMY_NAME)) {
         float scale = Float.MAX_VALUE;
         int alpha = 255;
         for (int distance : new int[]{0, 4, 16, 32, 64, 128}) {
            var style = marker.appearance(distance);
            check(style.scale() > 0 && style.scale() < scale, "distance scaling " + marker);
            int opacity = style.color() >>> 24;
            check(opacity > 0 && opacity < alpha, "distance fading " + marker);
            check((style.color() & 0xFFFFFF) == (marker == FactionMarker.ENEMY_NAME ? 0xFF5353 : 0x4BAAFF), "marker RGB");
            scale = style.scale();
            alpha = opacity;
         }
      }
   }

   private static void snapshots() {
      var e = populate(6, 3, 0);
      var client = new ClientFactionState();
      var tracked = List.of(id(2));
      String world = "minecraft:overworld";
      var first = FactionSnapshot.create(e, id(1), 1, world, tracked);
      client.accept(first, world);
      check(first.special() == 2 && first.tactical() == 1 && first.members().size() == 1, "global counts vs tracked roster");
      e.manage(id(2), FORCED, SPECIAL_OPERATIONS);
      client.accept(FactionSnapshot.create(e, id(1), 2, world, tracked), world);
      client.accept(first, world);
      check(client.current(world).members().get(id(2)) == SPECIAL_OPERATIONS, "stale snapshot after transfer");
      e.logout(id(2));
      client.accept(FactionSnapshot.create(e, id(1), 3, world, tracked), world);
      check(client.current(world).members().isEmpty(), "logout removes marker");
      e.login(id(2), "two", 50, 50);
      client.accept(FactionSnapshot.create(e, id(1), 4, world, tracked), world);
      check(client.current(world).members().size() == 1, "reconnect restores marker");
      client.resetView();
      client.accept(first, world);
      check(client.current(world) == null, "no previous life");
      client.accept(FactionSnapshot.create(e, id(1), 5, world, tracked), "minecraft:the_nether");
      check(client.current(world) == null, "dimension mismatch");
      client = new ClientFactionState();
      client.accept(first, world);
      check(client.current(world) == first, "new connection restarts sequence");
      e.manage(id(1), SUSPENDED, null);
      client.accept(FactionSnapshot.create(e, id(1), 6, world, tracked), world);
      check(client.current(world).members().isEmpty() && client.current(world).faction() == null, "suspended viewer");
   }
}
