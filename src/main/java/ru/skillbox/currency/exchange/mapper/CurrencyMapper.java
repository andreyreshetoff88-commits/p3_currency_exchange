package ru.skillbox.currency.exchange.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import ru.skillbox.currency.exchange.dto.CurrencyDto;
import ru.skillbox.currency.exchange.entity.Currency;
import ru.skillbox.currency.exchange.xml.Valute;

@Mapper(componentModel = "spring")
public interface CurrencyMapper {

    CurrencyDto convertToDto(Currency currency);

    Currency convertToEntity(CurrencyDto currencyDto);

    @Mapping(source = "numCode", target = "isoNumCode")
    @Mapping(source = "charCode", target = "isoCharCode")
    @Mapping(source = "nominal", target = "nominal")
    @Mapping(source = "name", target = "name")
    @Mapping(source = "value", target = "value", qualifiedByName = "stringToDouble")
    Currency convertValuteToEntity(Valute valute);

    @Named("stringToDouble")
    default Double stringToDouble(String value) {
        if (value == null) {
            return null;
        }
        return Double.parseDouble(value.replace(",", "."));
    }
}
