package com.workbench.vndlst.service;

import com.workbench.vndlst.model.FieldLimits;
import com.workbench.vndlst.model.Vendor;

/** Which vendors the caller wants on the list. */
public enum VendorSelection {
    ACTIVE_ONLY,
    ALL,
    /** The caller did not say. See {@link #includes}. */
    NOT_GIVEN;

    /**
     * Reads the one-character choice PALL of the RPG.
     *
     * <p>VNDLST-R01: only a capital Y asks for all vendors. Every other value, also blank or y, means active only.
     */
    public static VendorSelection ofCode(String code) {
        return FieldLimits.text(code, 1, "PALL").equals("Y") ? ALL : ACTIVE_ONLY;
    }

    /**
     * Whether the vendor is on the list.
     *
     * <p>VNDLST-R14: without a choice, the RPG fails as soon as it needs the choice, so a list without any vendor
     * still ends normally. It certainly needs the choice for a vendor that is not active. For an active vendor the RPG
     * source does not show it. Java fails there too, so that a forgotten choice is always noticed and does not depend
     * on which vendors happen to be in the table.
     *
     * @throws IllegalStateException if the caller did not say which vendors to list
     */
    boolean includes(Vendor vendor) {
        return switch (this) {
            // VNDLST-R01, VNDLST-R02: other vendors are left out without a message.
            case ACTIVE_ONLY -> vendor.isActive();
            case ALL -> true;
            case NOT_GIVEN -> throw new IllegalStateException(
                    "The caller must say whether to list all vendors (Y) or only active vendors (N)");
        };
    }
}
