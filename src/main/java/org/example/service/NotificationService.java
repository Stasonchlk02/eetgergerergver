package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.bot.InterviewBot;
import org.example.model.Interview;
import org.example.repository.InterviewRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final InterviewRepository interviewRepository;
    private final InterviewBot bot;

    @Scheduled(cron = "0 0 * * * *")
    public void sendReminders() {

        for (Interview interview : interviewRepository.findAll()) {

            if (!interview.isReminderSent()
                    && interview.getTimeSlot().getDateTime()
                    .toLocalDate().equals(LocalDate.now())) {

                bot.send(interview.getClient().getTelegramId(),
                        "Напоминание! Сегодня собеседование в "
                                + interview.getTimeSlot().getVenue());

                interview.setReminderSent(true);
                interviewRepository.save(interview);
            }
        }
    }
}