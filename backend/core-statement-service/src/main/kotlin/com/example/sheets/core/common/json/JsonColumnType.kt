package com.example.sheets.core.common.json

import com.example.sheets.core.export.contract.EnumOption
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.KotlinModule
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

object JsonMapper {
    val mapper: ObjectMapper =
        ObjectMapper()
            .registerModule(KotlinModule.Builder().build())
            .registerModule(JavaTimeModule())
            .findAndRegisterModules()
}

@Converter
class MapJsonConverter : AttributeConverter<Map<String, Any?>?, String?> {
    override fun convertToDatabaseColumn(attribute: Map<String, Any?>?): String? {
        if (attribute == null) return null
        return JsonMapper.mapper.writeValueAsString(attribute)
    }

    override fun convertToEntityAttribute(dbData: String?): Map<String, Any?>? {
        if (dbData.isNullOrBlank()) return null
        val type =
            JsonMapper.mapper.typeFactory.constructMapType(
                LinkedHashMap::class.java,
                String::class.java,
                Any::class.java,
            )
        return JsonMapper.mapper.readValue(dbData, type)
    }
}

@Converter
class StringMapJsonConverter : AttributeConverter<Map<String, String>?, String?> {
    override fun convertToDatabaseColumn(attribute: Map<String, String>?): String? {
        if (attribute == null) return null
        return JsonMapper.mapper.writeValueAsString(attribute)
    }

    override fun convertToEntityAttribute(dbData: String?): Map<String, String>? {
        if (dbData.isNullOrBlank()) return null
        val type =
            JsonMapper.mapper.typeFactory.constructMapType(
                LinkedHashMap::class.java,
                String::class.java,
                String::class.java,
            )
        return JsonMapper.mapper.readValue(dbData, type)
    }
}

@Converter
class EnumOptionListJsonConverter : AttributeConverter<List<EnumOption>?, String?> {
    override fun convertToDatabaseColumn(attribute: List<EnumOption>?): String? {
        if (attribute == null) return null
        return JsonMapper.mapper.writeValueAsString(attribute)
    }

    override fun convertToEntityAttribute(dbData: String?): List<EnumOption>? {
        if (dbData.isNullOrBlank()) return null
        val type =
            JsonMapper.mapper.typeFactory.constructCollectionType(
                ArrayList::class.java,
                EnumOption::class.java,
            )
        return JsonMapper.mapper.readValue(dbData, type)
    }
}
