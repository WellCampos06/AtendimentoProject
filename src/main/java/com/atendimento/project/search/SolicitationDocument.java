package com.atendimento.project.search;

import com.atendimento.project.entity.Solicitation;
import com.atendimento.project.entity.enums.Priority;
import com.atendimento.project.entity.enums.ServiceType;
import com.atendimento.project.entity.enums.SolicitationStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.DateFormat;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Document(indexName = "solicitations")
@Getter
@Setter
@NoArgsConstructor
public class SolicitationDocument {
    @Id
    private Long id;

    @Field(type = FieldType.Long)
    private Long ownerId;

    @Field(type = FieldType.Text)
    private String title;

    @Field(type = FieldType.Text)
    private String description;

    @Field(type = FieldType.Keyword)
    private SolicitationStatus status;

    @Field(type = FieldType.Keyword)
    private ServiceType serviceType;

    @Field(type = FieldType.Keyword)
    private Priority priority;

    @Field(type = FieldType.Keyword)
    private String state;

    @Field(type = FieldType.Keyword)
    private String city;

    @Field(type = FieldType.Double)
    private Double estimatedValue;

    @Field(type = FieldType.Date, format = DateFormat.date)
    private LocalDate preferredDate;

    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second)
    private LocalDateTime createdAt;

    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second)
    private LocalDateTime updatedAt;

    public static SolicitationDocument from(Solicitation s) {
        SolicitationDocument doc = new SolicitationDocument();
        doc.id = s.getId();
        doc.ownerId = s.getOwner().getId();
        doc.title = s.getTitle();
        doc.description = s.getDescription();
        doc.status = s.getStatus();
        doc.serviceType = s.getServiceType();
        doc.priority = s.getPriority();
        doc.state = s.getState();
        doc.city = s.getCity();
        doc.estimatedValue = s.getEstimatedValue() != null ? s.getEstimatedValue().doubleValue() : null;
        doc.preferredDate = s.getPreferredDate();
        doc.createdAt = s.getCreatedAt();
        doc.updatedAt = s.getUpdatedAt();
        return doc;
    }
}
