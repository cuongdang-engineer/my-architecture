package com.example.luckydraw.lab;

public interface LoadListener {

    void onCompleted(boolean answered, long latencyNanos);
}
