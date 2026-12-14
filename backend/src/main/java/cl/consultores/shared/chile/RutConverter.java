package cl.consultores.shared.chile;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Stores a {@link Rut} as {@code varchar} in normalized form ({@code 12345678-5}). */
@Converter
public class RutConverter implements AttributeConverter<Rut, String> {

    @Override
    public String convertToDatabaseColumn(Rut rut) {
        return rut == null ? null : rut.normalized();
    }

    @Override
    public Rut convertToEntityAttribute(String value) {
        return value == null ? null : Rut.parse(value);
    }
}
