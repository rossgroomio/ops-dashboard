package com.marlowefinch.ops;

import java.util.List;

/** One or more request parameters are invalid; rendered as 400 by {@link ApiExceptionHandler}. */
public class InvalidQueryParametersException extends RuntimeException {

    private final List<String> errors;

    public InvalidQueryParametersException(List<String> errors) {
        super(String.join("; ", errors));
        this.errors = List.copyOf(errors);
    }

    public List<String> errors() {
        return errors;
    }
}
