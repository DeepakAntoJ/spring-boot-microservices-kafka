package com.projectone.bookingservice.service;

import com.projectone.bookingservice.client.InventoryServiceClient;
import com.projectone.bookingservice.entity.Customer;
import com.projectone.bookingservice.event.BookingEvent;
import com.projectone.bookingservice.repository.CustomerRepository;
import com.projectone.bookingservice.request.BookingRequest;
import com.projectone.bookingservice.response.BookingResponse;
import com.projectone.bookingservice.response.InventoryResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.awt.print.Book;
import java.math.BigDecimal;

@Service
@Slf4j
public class BookingService {

    private final CustomerRepository customerRepository;
    private final InventoryServiceClient inventoryServiceClient;
    private final KafkaTemplate<String , BookingEvent> kafkaTemplate;

    @Autowired
    public BookingService(final CustomerRepository customerRepository , final InventoryServiceClient inventoryServiceClient , final KafkaTemplate<String , BookingEvent> kafkaTemplate){
        this.customerRepository = customerRepository;
        this.inventoryServiceClient = inventoryServiceClient;
        this.kafkaTemplate = kafkaTemplate;
    }

    public BookingResponse createBooking(final BookingRequest request){

        final Customer customer = customerRepository.findById(request.getUserId()).orElse(null);

        if(customer == null){
            throw new RuntimeException("User not found");
        }
        log.info("Here first");

        final InventoryResponse inventoryResponse = inventoryServiceClient.getInventory(request.getEventId());
        if(inventoryResponse.getCapacity() < request.getTicketCount()){
            throw new RuntimeException("Not enough inventory");
        }
        log.info("Here second");

        final BookingEvent bookingEvent = createBookingEvent(request , customer , inventoryResponse);
        log.info("Here third");
        kafkaTemplate.send("booking" , bookingEvent);
        log.info("Booking sent to Kafka : {}" , bookingEvent);
        return BookingResponse.builder()
                .userId(bookingEvent.getUserId())
                .eventId(bookingEvent.getEventId())
                .ticketCount(bookingEvent.getTicketCount())
                .totalPrice(bookingEvent.getTotalPrice())
                .build();
    }

    private BookingEvent createBookingEvent(final BookingRequest request , final Customer customer , final InventoryResponse inventoryResponse){
        return BookingEvent.builder()
                .userId(customer.getId())
                .eventId(request.getEventId())
                .ticketCount(request.getTicketCount())
                .totalPrice(inventoryResponse.getTicketPrice().multiply(BigDecimal.valueOf(request.getTicketCount())))
                .build();
    }
}
