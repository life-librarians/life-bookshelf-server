package com.lifelibrarians.lifebookshelf.publication.domain;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lifelibrarians.lifebookshelf.exception.status.PublicationExceptionStatus;
import com.lifelibrarians.lifebookshelf.log.Logging;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;

import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
@Logging
@Slf4j
@Profile("prod")
public class ProdPublicationManager implements PublicationManager {

    private final LambdaClient lambdaClient;
    private final ObjectMapper objectMapper;

    public void invokeNewPublicationProcessor(Long publicationId) {
        String functionName = "NewPublicationProcessor";

        try {
            ObjectNode payloadNode = objectMapper.createObjectNode();
            ObjectNode bodyNode = objectMapper.createObjectNode();
            bodyNode.put("publicationId", publicationId);
            payloadNode.set("body", bodyNode);

            String payload = objectMapper.valueToTree(payloadNode).toString();

            System.out.println("Payload: " + payload);

            InvokeRequest invokeRequest = InvokeRequest.builder()
                    .functionName(functionName)
                    .payload(SdkBytes.fromString(payload, StandardCharsets.UTF_8))
                    .build();

            InvokeResponse invokeResponse = lambdaClient.invoke(invokeRequest);
            String responsePayload = invokeResponse.payload().asString(StandardCharsets.UTF_8);
            
            JsonNode jsonResponse = objectMapper.readTree(responsePayload);
            if (!jsonResponse.has("statusCode") ||
                    (jsonResponse.has("statusCode") && jsonResponse.get("statusCode").asInt() != 200)) {
                log.error("Lambda function returned: {}", responsePayload);
                throw PublicationExceptionStatus.PUBLICATION_PROCESSOR_FAILED.toDomainException();
            }
            log.info("Lambda function returned: {}", responsePayload);
        } catch (Exception e) {
            log.error("Error invoking lambda function: {}", e.getMessage());
            throw PublicationExceptionStatus.PUBLICATION_PROCESSOR_FAILED.toDomainException();
        }
    }
}
