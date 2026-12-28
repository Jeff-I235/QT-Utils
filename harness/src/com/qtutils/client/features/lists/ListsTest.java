package com.qtutils.client.features.lists;

import java.util.ArrayList;
import java.util.List;

//Checks the keybinds, waypoints and players lists: keys, typed waypoints, saved values, who joins and leaves
public final class ListsTest {

    private static int checks;
    private static int failed;

    private static void check(boolean ok, String what) {
        checks++;
        if (ok) return;
        failed++;
        System.out.println("FAILED: " + what);
    }

    private static Keybind bind(String text, String key, int modifiers) {
        Keybind bind = new Keybind();
        bind.text = text;
        bind.setKey(key, modifiers);
        return bind;
    }

    private static void keys() {
        Keybind plain = bind("/pets", "key.keyboard.e", 0);
        Keybind ctrl = bind("/ec", "key.keyboard.e", Keybind.CTRL);
        Keybind release = bind("/warp void", "key.keyboard.b", 0);
        release.moment = Keybind.Moment.RELEASE;
        List<Keybind> binds = new ArrayList<>(List.of(plain, ctrl, release));
        KeyPresses keys = new KeyPresses();
        check(keys.press(binds, "key.keyboard.e", 0) == plain, "a key runs its keybind");
        check(keys.release("key.keyboard.e") == null, "a press keybind does nothing on release");
        check(keys.press(binds, "key.keyboard.e", Keybind.CTRL) == ctrl, "the keybind with Ctrl wins while Ctrl is held");
        check(keys.press(binds, "key.keyboard.e", Keybind.SHIFT) == plain, "a key still works while sneaking");
        check(keys.press(binds, "key.keyboard.b", 0) == null, "a release keybind waits");
        check(keys.release("key.keyboard.b") == release, "and runs on release");
        check(keys.release("key.keyboard.b") == null, "only once");
        keys.press(binds, "key.keyboard.b", 0);
        release.on = false;
        check(keys.release("key.keyboard.b") == null, "not when it was switched off meanwhile");
        plain.on = false;
        check(keys.press(binds, "key.keyboard.e", 0) == null, "a keybind that is off does nothing");
        plain.on = true;
        plain.text = "  ";
        check(keys.press(binds, "key.keyboard.e", 0) == null, "nor one without a command");
        check(keys.press(binds, "key.keyboard.x", 0) == null, "nor a key without a keybind");

        Keybind shift = bind("/hub", "key.keyboard.left.shift", Keybind.SHIFT | Keybind.ALT);
        check(shift.modifiers == Keybind.ALT, "Shift is not its own modifier");
        check(keys.press(List.of(shift), "key.keyboard.left.shift", Keybind.SHIFT | Keybind.ALT) == shift, "Alt and Shift");
        check(Keybind.isModifier("key.keyboard.right.control") && !Keybind.isModifier("key.keyboard.v"), "which keys are modifiers");
        Keybind same = bind("/bz", "key.keyboard.e", Keybind.CTRL);
        binds.add(same);
        check(KeyPresses.sameKey(binds, same) == ctrl, "two keybinds on one key are noticed");
        check(KeyPresses.sameKey(binds, plain) == null, "Ctrl and the key is another key");
        check(KeyPresses.sameKey(List.of(new Keybind(), new Keybind()), new Keybind()) == null, "no key is no clash");
        Keybind cleared = bind("/ec", "", Keybind.CTRL);
        check(cleared.modifiers == 0 && !cleared.isBlank() && new Keybind().isBlank(), "no key has no modifiers");
    }

    private static void typed() {
        WaypointInput none = WaypointInput.read("");
        check(none.error() == null && none.place() == null && none.name().isEmpty() && none.showName() && none.beam(), "nothing typed is every default");
        WaypointInput all = WaypointInput.read("-560 52 -270 Bruiser spot name=off beam=off");
        check(all.place()[0] == -560 && all.place()[1] == 52 && all.place()[2] == -270, "coordinates");
        check(all.name().equals("Bruiser spot") && !all.showName() && !all.beam(), "a name with a space, and both switches");
        WaypointInput place = WaypointInput.read("1 2 3");
        check(place.place() != null && place.name().isEmpty() && place.beam(), "only coordinates");
        WaypointInput name = WaypointInput.read("Gate BEAM=off");
        check(name.place() == null && name.name().equals("Gate") && !name.beam() && name.showName(), "only a name and a switch");
        WaypointInput decimals = WaypointInput.read("-1.5, 70.0, 3.9 Here");
        check(decimals.place()[0] == -2 && decimals.place()[1] == 70 && decimals.place()[2] == 3, "decimals and commas give the block");
        check(WaypointInput.read("4 eye spot").name().equals("4 eye spot"), "a name can start with a number");
        check(WaypointInput.read("1 2 3 4").name().equals("4"), "a name can be a number after coordinates");
        check(WaypointInput.read("10 20").error() != null && WaypointInput.read("10").error() != null, "two numbers or one is a mistake");
        check(WaypointInput.read("10 20 Gate").error() != null, "also with a name");
        check(WaypointInput.read("Gate beam=maybe").error() != null && WaypointInput.read("name=").error() != null, "a switch is on or off");
        check(WaypointInput.read("x".repeat(90)).name().length() == Waypoint.MAX_NAME, "a long name is cut");
        check(WaypointInput.read("999999999 0 0").place()[0] == 30_000_000, "coordinates stay in the world");
    }

    private static void entries() {
        List<Waypoint> waypoints = new ArrayList<>();
        check(Waypoint.nextName(waypoints).equals("waypoint 1"), "the first waypoint");
        Waypoint second = new Waypoint();
        second.name = "Waypoint 2";
        waypoints.add(second);
        check(Waypoint.nextName(waypoints).equals("waypoint 3"), "a number that is taken is skipped");
        Waypoint damaged = new Waypoint();
        damaged.name = null;
        damaged.island = null;
        damaged.color = -1;
        damaged.x = Integer.MAX_VALUE;
        damaged.repair();
        check(damaged.name.isEmpty() && damaged.island.isEmpty() && damaged.color == 0xFFFFFF && damaged.x == 30_000_000, "a damaged waypoint is repaired");
        Keybind bind = new Keybind();
        bind.text = null;
        bind.key = null;
        bind.action = null;
        bind.moment = null;
        bind.modifiers = 0xFF;
        bind.repair();
        check(bind.isBlank() && bind.action == Keybind.Action.SEND && bind.moment == Keybind.Moment.PRESS && bind.modifiers == 7, "a damaged keybind is repaired");
        WatchedPlayer player = new WatchedPlayer();
        player.name = "not a name!";
        player.note = null;
        player.alert = null;
        player.repair();
        check(player.name.isEmpty() && player.note.isEmpty() && player.alert == WatchedPlayer.Alert.CHAT, "a damaged player is repaired");
        player.name = "ExamplePlayer";
        check(WatchedPlayer.find(List.of(player), "exampleplayer") == player && WatchedPlayer.find(List.of(new WatchedPlayer()), "") == null, "players are found in any case");
        check(WatchedPlayer.Alert.BOTH.inChat() && WatchedPlayer.Alert.BOTH.asTitle() && !WatchedPlayer.Alert.CHAT.asTitle() && !WatchedPlayer.Alert.TITLE.inChat(), "where a notice shows");
    }

    private static boolean only(List<LobbyWatch.Change> changes, String name, LobbyWatch.Kind kind) {
        return changes.equals(List.of(new LobbyWatch.Change(name, kind)));
    }

    private static void lobby() {
        LobbyWatch watch = new LobbyWatch();
        watch.lobbyChanged(0);
        check(watch.look(null, List.of("A"), 1_000).isEmpty() && !watch.isHere("A"), "nothing while the lobby is loading");
        check(only(watch.look("m1", List.of("A"), 2_000), "A", LobbyWatch.Kind.ALREADY_HERE), "someone who was there");
        check(only(watch.look("m1", List.of("A", "B"), 9_000), "B", LobbyWatch.Kind.ALREADY_HERE), "the tab list fills up slowly");
        check(only(watch.look("m1", List.of("A", "B", "C"), 20_000), "C", LobbyWatch.Kind.JOINED), "someone who joins");
        check(watch.look("m1", List.of("A", "C"), 23_000).isEmpty() && watch.isHere("b"), "a row missing for a moment");
        check(watch.look("m1", List.of("A", "B", "C"), 24_000).isEmpty(), "that comes back");
        check(watch.look("m1", List.of("A", "C"), 25_000).isEmpty(), "gone again");
        check(only(watch.look("m1", List.of("A", "C"), 30_000), "B", LobbyWatch.Kind.LEFT) && !watch.isHere("B"), "and stays gone");
        check(only(watch.look("m1", List.of("A", "B", "C"), 40_000), "B", LobbyWatch.Kind.JOINED), "and joins again");
        watch.lobbyChanged(50_000);
        check(!watch.isHere("A"), "nobody is known in a new lobby");
        check(only(watch.look("m2", List.of("A"), 51_000), "A", LobbyWatch.Kind.ALREADY_HERE), "leaving yourself is not them leaving");
        check(only(watch.look("m3", List.of("A"), 90_000), "A", LobbyWatch.Kind.ALREADY_HERE), "another lobby without a new world");
        LobbyWatch late = new LobbyWatch();
        late.lobbyChanged(0);
        check(late.look("m1", List.of("A"), 60_000).isEmpty() && late.isHere("A"), "a list filled in later tells nothing about who is there");
        check(only(late.look("m1", List.of("A", "B"), 61_000), "B", LobbyWatch.Kind.JOINED), "but does about who joins then");
    }

    public static void main(String[] args) {
        keys();
        typed();
        entries();
        lobby();
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
