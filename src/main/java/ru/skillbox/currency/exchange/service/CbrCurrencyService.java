package ru.skillbox.currency.exchange.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import ru.skillbox.currency.exchange.entity.Currency;
import ru.skillbox.currency.exchange.mapper.CurrencyMapper;
import ru.skillbox.currency.exchange.repository.CurrencyRepository;
import ru.skillbox.currency.exchange.xml.ValCurs;
import ru.skillbox.currency.exchange.xml.Valute;

import javax.annotation.PostConstruct;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.Unmarshaller;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class CbrCurrencyService {
    @Value("${currency.cbr.url}")
    private String cbrUrl;
    private final RestTemplate restTemplate = new RestTemplate();
    private final CurrencyMapper mapper;
    private final CurrencyRepository currencyRepository;

    @PostConstruct
    public void init(){
        log.info("Выполняем первоначальную загрузку валют из ЦБ РФ при старте приложения");
        updateCurrencies();
    }

    public ValCurs loadCurrenciesFromCbr() {
        log.info("Начинаем загрузку данных с ЦБ РФ по URL: {}", cbrUrl);

        try {
            String xml = restTemplate.getForObject(cbrUrl, String.class);
            log.info("XML успешно загружен, длина: {} символов", xml.length());

            JAXBContext jaxbContext = JAXBContext.newInstance(ValCurs.class);
            Unmarshaller jaxbUnmarshaller = jaxbContext.createUnmarshaller();

            ValCurs valCurs = (ValCurs) jaxbUnmarshaller.unmarshal(new StringReader(xml));

            log.info("Парсинг завершен успешно, получено {} валют",
                    valCurs.getValute() != null ? valCurs.getValute().size() : 0);

            return valCurs;
        } catch (Exception e) {
            log.error("Ошибка при загрузке или парсинге XML с ЦБ РФ: {}", e.getMessage(), e);
            throw new RuntimeException("Не удалось загрузить данные с ЦБ РФ", e);
        }
    }

    @Scheduled(cron = "0 0 * * * *")
    public void updateCurrencies() {
        log.info("Начинаем обновление курсов валют из ЦБ РФ");

        List<Valute> valutes = loadCurrenciesFromCbr().getValute();
        if (valutes == null || valutes.isEmpty()) {
            log.warn("Не получено ни одной валюты для обновления");
            return;
        }

        List<Currency> currenciesToSave = new ArrayList<>();
        AtomicInteger updated = new AtomicInteger();
        AtomicInteger created = new AtomicInteger();

        valutes.forEach(valute -> {
            Optional<Currency> existing = currencyRepository.findByIsoCharCode(valute.getCharCode());
            if (existing.isPresent()) {
                Currency currency = existing.get();
                currency.setName(valute.getName());
                currency.setNominal(valute.getNominal());
                currency.setValue(parseValue(valute.getValue()));
                currency.setIsoNumCode(valute.getNumCode());

                currenciesToSave.add(currency);
                updated.getAndIncrement();
            } else {
                currenciesToSave.add(mapper.convertValuteToEntity(valute));
                created.getAndIncrement();
            }
        });

        currencyRepository.saveAll(currenciesToSave);
        log.info("Обновление завершено: создано {} записей, обновлено {} записей", created, updated);
    }

    private Double parseValue(String value) {
        if (value == null) {
            return null;
        }
        return Double.parseDouble(value.replace(",", "."));
    }
}
