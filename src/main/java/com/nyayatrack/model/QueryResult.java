package com.nyayatrack.model;

import java.util.List;

/** Generic result of any SELECT: column names + rows of text. Used by the Analytics tab. */
public record QueryResult(List<String> columns, List<List<String>> rows) {
}
