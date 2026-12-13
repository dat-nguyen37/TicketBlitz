package com.ticketblitz.ticket.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReleaseSeatsRequest {

    @NotEmpty(message = "Seat codes must not be empty")
    private List<String> seatCodes;
}
