package com.example.luckydraw.service;

import com.example.luckydraw.repository.Prize;
import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

@Component
public class PrizeDraw {

    private final RandomGenerator randomGenerator;

    PrizeDraw(RandomGenerator randomGenerator) {
        this.randomGenerator = randomGenerator;
    }

    public List<Prize> drawCandidates(List<Prize> prizesByHighestTier) {
        int ticket = randomGenerator.nextInt(1000);
        int upperBound = 0;
        for (int index = 0; index < prizesByHighestTier.size(); index++) {
            upperBound += prizesByHighestTier.get(index).oddsPerMille();
            if (ticket < upperBound) {
                return prizesByHighestTier.subList(index, prizesByHighestTier.size());
            }
        }
        return List.of();
    }
}
