package com.qtutils.client.data;

import com.qtutils.client.data.ArrowVolleys.Owner;

//Checks for matching the extra arrows of a shot to their shooter
public final class ArrowVolleysTest {

    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        ArrowVolleys volleys = new ArrowVolleys();
        volleys.add(1, Owner.OTHER, -689.125, 8.75, -268.0625, 0);
        volleys.add(2, null, -689.125, 8.25, -268.0625, 50);
        volleys.add(3, null, -689.125, 8.75, -268.0625, 170);
        check(volleys.ownerOf(1) == Owner.OTHER, "a named arrow keeps its shooter");
        check(volleys.ownerOf(2) == Owner.OTHER, "one half a block lower belongs to the same shot");
        check(volleys.ownerOf(3) == Owner.OTHER, "so does a late one at the same height");

        volleys.add(4, null, -689.0, 8.25, -268.0625, 200);
        check(volleys.ownerOf(4) == null, "one from another spot is left unknown");
        volleys.add(5, null, -689.125, 7.0, -268.0625, 200);
        check(volleys.ownerOf(5) == null, "one much lower is left unknown");
        volleys.add(6, null, -689.125, 9.25, -268.0625, 200);
        check(volleys.ownerOf(6) == null, "one higher up is left unknown");
        volleys.add(7, null, -689.125, 8.25, -268.0625, ArrowVolleys.WINDOW_MS + 1);
        check(volleys.ownerOf(7) == null, "one too long after is left unknown");

        volleys.add(8, Owner.OTHER, 1.0, 5.0, 1.0, 5_000);
        volleys.add(9, Owner.YOU, 1.0, 5.0, 1.0, 5_100);
        volleys.add(10, null, 1.0, 4.5, 1.0, 5_100);
        check(volleys.ownerOf(10) == Owner.YOU, "the latest shot from a spot takes the arrows");
        check(volleys.ownerOf(8) == Owner.OTHER, "earlier arrows are not changed by it");

        volleys.remove(8);
        check(volleys.ownerOf(8) == null, "a gone arrow is forgotten");
        volleys.clear();
        volleys.add(11, null, 1.0, 4.5, 1.0, 5_200);
        check(volleys.ownerOf(9) == null && volleys.ownerOf(11) == null, "clearing forgets everything");

        check(ArrowVolleys.isRealPlayer(4, "Azurewave_1"), "an account is a player");
        check(!ArrowVolleys.isRealPlayer(2, "5bh3zc32hm"), "a version 2 id is a mob");
        check(!ArrowVolleys.isRealPlayer(4, "Deadgehog "), "so is a name with a space in it");
        check(!ArrowVolleys.isRealPlayer(4, "\u00a7eBrigette"), "and one with a colour code");

        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(boolean passed, String what) {
        checks++;
        if (passed) return;
        failed++;
        System.out.println("FAILED: " + what);
    }
}
