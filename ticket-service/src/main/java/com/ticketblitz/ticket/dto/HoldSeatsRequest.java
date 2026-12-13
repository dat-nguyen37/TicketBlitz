package com.ticketblitz.ticket.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoldSeatsRequest {

    @NotEmpty(message = "At least one seat code must be selected")
    @Size(max = 6, message = "Cannot hold more than 6 seats at once")
    private List<String> seatCodes;

    private UUID orderId;
}
