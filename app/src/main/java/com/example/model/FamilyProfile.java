package com.example.model;

import java.util.Objects;

public final class FamilyProfile {
    private final ParentRole role;
    private final String familyCode;
    private final String babyName;
    private final String birthDate;

    public FamilyProfile(ParentRole role, String familyCode, String babyName, String birthDate) {
        this.role = role;
        this.familyCode = familyCode;
        this.babyName = babyName;
        this.birthDate = birthDate;
    }

    public ParentRole getRole() { return role; }
    public String getFamilyCode() { return familyCode; }
    public String getBabyName() { return babyName; }
    public String getBirthDate() { return birthDate; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FamilyProfile)) return false;
        FamilyProfile that = (FamilyProfile) o;
        return role == that.role
                && Objects.equals(familyCode, that.familyCode)
                && Objects.equals(babyName, that.babyName)
                && Objects.equals(birthDate, that.birthDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(role, familyCode, babyName, birthDate);
    }
}
