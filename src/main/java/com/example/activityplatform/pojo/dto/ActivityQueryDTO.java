package com.example.activityplatform.pojo.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.OffsetDateTime;

@Data
public class ActivityQueryDTO {
    private String keyword;
    @Min(1)
    private Long categoryId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private OffsetDateTime from;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private OffsetDateTime to;
    @NotNull @Min(1)
    private Integer page = 1;
    @NotNull @Min(1) @Max(50)
    private Integer pageSize = 10;

    @AssertTrue
    public boolean isTimeRangeValid() {
        return from == null || to == null || from.isBefore(to);
    }
}
