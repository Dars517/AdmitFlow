package com.admitflow.security;

import java.util.UUID;

public interface StaffPrincipal {

    UUID getStaffId();

    UUID getInstitutionId();

    String getStaffName();
}