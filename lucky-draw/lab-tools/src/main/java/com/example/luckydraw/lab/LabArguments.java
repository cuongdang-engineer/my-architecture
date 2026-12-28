package com.example.luckydraw.lab;

import java.util.HashMap;
import java.util.Map;

record LabArguments(Map<String, String> values) {

    static LabArguments parse(String[] arguments, Map<String, String> defaults) {
        var values = new HashMap<>(defaults);
        for (var argument : arguments) {
            var parts = argument.split("=", 2);
            if (parts.length != 2 || !defaults.containsKey(parts[0])) {
                throw new IllegalArgumentException("Unknown argument " + argument + ", expected " + defaults.keySet());
            }
            values.put(parts[0], parts[1]);
        }
        return new LabArguments(values);
    }

    String text(String name) {
        return values.get(name);
    }

    int positiveNumber(String name) {
        int number = Integer.parseInt(values.get(name));
        if (number < 1) {
            throw new IllegalArgumentException(name + " must be at least 1");
        }
        return number;
    }
}
