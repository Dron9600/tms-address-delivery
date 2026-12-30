package kz.tms.order;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kz.tms.common.Phone;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class OrderForm {

    @NotBlank(message = "Укажите получателя")
    @Size(max = 150, message = "Не длиннее 150 символов")
    private String recipientName;

    @NotBlank(message = "Укажите телефон")
    @Phone
    private String recipientPhone;

    @NotBlank(message = "Укажите адрес")
    @Size(max = 300, message = "Не длиннее 300 символов")
    private String address;

    @Size(max = 500, message = "Не длиннее 500 символов")
    private String comment;

    @NotBlank(message = "Опишите груз")
    @Size(max = 300, message = "Не длиннее 300 символов")
    private String cargo;

    @NotNull(message = "Укажите число мест")
    @Min(value = 1, message = "Не меньше одного места")
    @Max(value = 1000, message = "Не больше 1000 мест")
    private Integer places = 1;

    @DecimalMin(value = "0.01", message = "Вес должен быть больше нуля")
    @DecimalMax(value = "99999", message = "Слишком большой вес")
    @Digits(integer = 5, fraction = 2, message = "Не больше двух знаков после запятой")
    private BigDecimal weightKg;

    @NotNull(message = "Выберите дату")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate deliveryDate;

    @NotNull(message = "Выберите интервал")
    private TimeSlot timeSlot;
}
