package com.company.docs.search.service.llm;

public class FakeLlmClient implements LlmClient {

    @Override
    public String generate(String prompt) {
        return "Based on the retrieved internal documentation, use the cited chunks to answer this question. [1]";
    }
}
