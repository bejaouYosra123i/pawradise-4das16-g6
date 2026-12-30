package com.pawradise.lostandfoundservice.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** Authenticated integration view with the adoption reference used by the adoption service. */
public record MemberReport(@JsonUnwrapped PublicReport report, Long adoptionListingId) {}
