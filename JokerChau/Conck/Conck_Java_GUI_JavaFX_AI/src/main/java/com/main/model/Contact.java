package com.main.model;

import java.util.List;

public record Contact(
        String name,
        String gender,
        List<String> numbers,
        List<String> addresses,
        List<String> emails,
        List<String> tags
) {
    public Contact {
        name = name == null ? "" : name;
        gender = gender == null ? "" : gender;
        numbers = numbers == null ? List.of() : List.copyOf(numbers);
        addresses = addresses == null ? List.of() : List.copyOf(addresses);
        emails = emails == null ? List.of() : List.copyOf(emails);
        tags = tags == null ? List.of() : List.copyOf(tags);
    }

    /** 卡片上显示的标签：最先添加的那个标签。 */
    public String primaryTag() {
        return tags.isEmpty() ? "" : tags.get(0);
    }

    @Override
    public String toString() {
        return name + " | " + String.join(", ", numbers);
    }
}
