package com.k33bz.postbox;

/**
 * One line of a gift list (an outbox request, a pen pal's thank-you, the first letter): an item id
 * and how many. Public fields for Gson. A count below 1 gives nothing, so both keys are needed.
 */
public final class Gift {
    public String id;
    public int count;

    public Gift() {
    }

    public Gift(String id, int count) {
        this.id = id;
        this.count = count;
    }
}
