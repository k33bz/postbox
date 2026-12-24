package com.k33bz.postbox;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Emeralds are money, and postage is paid from the same inventory the mailed item comes from. What
 * counts here: emeralds before = emeralds after + in the mail + paid, whatever is being mailed.
 */
class CheckoutTest {

    /** An inventory of emeralds and blocks, some of them in the main hand. */
    private static final class Pocket implements Checkout.Purse {
        int emeralds;
        int blocks;
        int handEmeralds;
        int handBlocks;
        int outEmeralds; // the stack that was taken out of the hand
        int outBlocks;
        boolean broken;

        Pocket(int emeralds, int blocks, int handEmeralds, int handBlocks) {
            this.emeralds = emeralds;
            this.blocks = blocks;
            this.handEmeralds = handEmeralds;
            this.handBlocks = handBlocks;
        }

        @Override
        public void emptyHand() {
            outEmeralds = handEmeralds;
            outBlocks = handBlocks;
            handEmeralds = 0;
            handBlocks = 0;
        }

        @Override
        public void refillHand() {
            handEmeralds = outEmeralds;
            handBlocks = outBlocks;
            outEmeralds = 0;
            outBlocks = 0;
        }

        @Override
        public int emeralds() {
            if (broken) {
                throw new IllegalStateException("counting failed");
            }
            return emeralds + handEmeralds;
        }

        @Override
        public int blocks() {
            return blocks + handBlocks;
        }

        @Override
        public void spend(int e, int b) {
            int fromHand = Math.min(e, handEmeralds);
            handEmeralds -= fromHand;
            emeralds -= e - fromHand;
            fromHand = Math.min(b, handBlocks);
            handBlocks -= fromHand;
            blocks -= b - fromHand;
        }

        int worth() {
            return emeralds + handEmeralds + 9 * (blocks + handBlocks);
        }

        int mailed() {
            return outEmeralds + 9 * outBlocks;
        }
    }

    @Test
    void noEmeraldIsMadeOrLostWhateverIsMailed() {
        for (int loose = 0; loose <= 12; loose++) {
            for (int blocks = 0; blocks <= 2; blocks++) {
                for (int hand = 0; hand <= 12; hand++) {
                    for (int handBlocks = 0; handBlocks <= 2; handBlocks++) {
                        for (int needed = 0; needed <= 14; needed++) {
                            for (boolean mails : new boolean[]{true, false}) {
                                Pocket p = new Pocket(loose, blocks, hand, handBlocks);
                                int before = p.worth();
                                int paid = Checkout.pay(p, needed, mails);
                                String at = loose + "+" + blocks + "b, hand " + hand + "+" + handBlocks + "b, needs "
                                        + needed + ", mails hand " + mails;
                                if (paid == Checkout.CANNOT_PAY) {
                                    assertEquals(before, p.worth(), at);
                                    assertEquals(hand, p.handEmeralds, at);
                                    assertEquals(handBlocks, p.handBlocks, at);
                                    assertEquals(0, p.mailed(), at);
                                } else {
                                    assertEquals(before, p.worth() + p.mailed() + paid, at);
                                    assertEquals(mails ? hand + 9 * handBlocks : 0, p.mailed(), at);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void theMailedStackDoesNotPayForItself() {
        Pocket p = new Pocket(1, 0, 64, 0);
        assertEquals(Checkout.CANNOT_PAY, Checkout.pay(p, 2, true));
        assertEquals(64, p.handEmeralds);
        assertEquals(1, p.emeralds);
    }

    @Test
    void theHandPaysWhenItIsNotWhatIsMailed() {
        Pocket p = new Pocket(0, 0, 5, 0);
        assertEquals(2, Checkout.pay(p, 2, false));
        assertEquals(3, p.handEmeralds);
    }

    @Test
    void theHandIsRefilledWhenSomethingBreaks() {
        Pocket p = new Pocket(3, 0, 10, 0);
        p.broken = true;
        assertThrows(IllegalStateException.class, () -> Checkout.pay(p, 1, true));
        assertEquals(10, p.handEmeralds);
        assertEquals(3, p.emeralds);
    }
}
