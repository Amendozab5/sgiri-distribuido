package com.sgiri.directorio.web;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

public final class DirectorioDtos {

    private DirectorioDtos() {
    }

    public record TechnicianResponse(String id, String employeeCode, String fullName, String zone,
                                     List<String> specialties, boolean available, int openTickets,
                                     boolean active) {
    }

    public record TechnicianRequest(@NotBlank String employeeCode, @NotBlank String fullName,
                                    String email, String zone, List<String> specialties,
                                    Boolean available) {
    }

    public record TechnicianPatch(String zone, List<String> specialties, Boolean available,
                                  Boolean active) {
    }

    public record ClientResponse(String id, String name, String taxId, String email, String phone,
                                 String branchId, boolean active) {
    }

    public record ClientRequest(@NotBlank String name, @NotBlank String taxId, String email,
                                String phone, String branchId) {
    }

    public record BranchResponse(String id, String name, String city, String address) {
    }

    public record CatalogItemResponse(String code, String name, boolean active) {
    }

    public record CatalogResponse(String code, String name, List<CatalogItemResponse> items) {
    }
}
