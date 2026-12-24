package com.k33bz.postbox;

/**
 * Paying at the post office counter, kept free of Minecraft types so the accounting is unit-tested.
 *
 * <p>The trap: postage comes out of the inventory, and the inventory includes the main hand. When
 * the stack being mailed is itself emeralds (or emerald blocks), paying from it and then mailing a
 * copy of it creates emeralds from nothing. So a stack that is being mailed leaves the hand BEFORE
 * anything is counted, and goes back untouched whenever the postage cannot be paid.</p>
 */
public final class Checkout {
    private Checkout() {
    }

    /** Returned by {@link #pay} when the postage cannot be covered. The purse is as it was. */
    public static final int CANNOT_PAY = -1;

    /** The sender's side of the counter. */
    public interface Purse {
        /** Take the whole main-hand stack out, so it is neither counted nor spent. */
        void emptyHand();

        /** Put exactly that stack back where it was. */
        void refillHand();

        int emeralds();

        int blocks();

        void spend(int emeralds, int blocks);
    }

    /**
     * Pay {@code needed} emeralds. With {@code mailsHand} the main-hand stack is what is being
     * mailed: it is out of the inventory when this returns a payment, and back in the hand when it
     * returns {@link #CANNOT_PAY} (or throws). Returns the emeralds actually paid, which is more
     * than needed when a block was split.
     */
    public static int pay(Purse purse, int needed, boolean mailsHand) {
        boolean paid = false;
        if (mailsHand) {
            purse.emptyHand();
        }
        try {
            int[] plan = Postage.paymentPlan(needed, purse.emeralds(), purse.blocks());
            if (plan == null) {
                return CANNOT_PAY;
            }
            purse.spend(plan[0], plan[1]);
            paid = true;
            return plan[2];
        } finally {
            if (mailsHand && !paid) {
                purse.refillHand();
            }
        }
    }
}
