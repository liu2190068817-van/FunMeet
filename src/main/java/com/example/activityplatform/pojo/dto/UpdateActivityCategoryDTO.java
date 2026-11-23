package com.example.activityplatform.pojo.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateActivityCategoryDTO {

    @Size(max = 50)
    @Pattern(regexp = "(?s).*\\S.*")
    private String name;

    @Size(max = 255)
    private String description;

    @PositiveOrZero
    private Integer sortOrder;
}
