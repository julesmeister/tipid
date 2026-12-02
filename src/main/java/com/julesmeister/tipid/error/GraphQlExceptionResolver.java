package com.julesmeister.tipid.error;

import java.util.Map;

import com.julesmeister.tipid.user.UserProfileAlreadyExistsException;
import com.julesmeister.tipid.user.UserProfileNotFoundException;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import jakarta.validation.ConstraintViolationException;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Component;

@Component
public class GraphQlExceptionResolver extends DataFetcherExceptionResolverAdapter {

    @Override
    protected GraphQLError resolveToSingleError(Throwable exception, DataFetchingEnvironment environment) {
        if (exception instanceof ConstraintViolationException validation) {
            var fields = validation.getConstraintViolations().stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .distinct()
                    .sorted()
                    .toList();
            return error(environment, ErrorType.BAD_REQUEST, "VALIDATION_FAILED",
                    "Input validation failed.", Map.of("fields", fields));
        }
        if (exception instanceof UserProfileAlreadyExistsException) {
            return error(environment, ErrorType.BAD_REQUEST, "PROFILE_ALREADY_EXISTS",
                    "A Tipid profile already exists for this account.", Map.of());
        }
        if (exception instanceof UserProfileNotFoundException) {
            return error(environment, ErrorType.NOT_FOUND, "PROFILE_NOT_FOUND",
                    "No Tipid profile exists for this account.", Map.of());
        }
        if (exception instanceof InvalidRequestException) {
            return error(environment, ErrorType.BAD_REQUEST, "INVALID_REQUEST",
                    exception.getMessage(), Map.of());
        }
        return null;
    }

    private GraphQLError error(DataFetchingEnvironment environment, ErrorType type, String code,
            String message, Map<String, Object> details) {
        var extensions = new java.util.HashMap<String, Object>(details);
        extensions.put("code", code);
        return GraphqlErrorBuilder.newError(environment)
                .errorType(type)
                .message(message)
                .extensions(extensions)
                .build();
    }
}
