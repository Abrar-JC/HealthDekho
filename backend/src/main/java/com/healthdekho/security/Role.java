package com.healthdekho.security;

/**
 * The two kinds of users. The role is NOT stored in the database:
 *  - ADMIN    = the user whose email equals ADMIN_EMAIL in .env
 *  - CUSTOMER = anyone whose email is in the customers table
 * The role is put inside the JWT token at login.
 */
public final class Role {

    public static final String CUSTOMER = "CUSTOMER";
    public static final String ADMIN = "ADMIN";

    private Role() {
        // only constants, no objects
    }
}
