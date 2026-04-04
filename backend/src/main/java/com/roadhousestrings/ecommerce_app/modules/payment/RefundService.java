package com.roadhousestrings.ecommerce_app.modules.payment;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.roadhousestrings.ecommerce_app.modules.payment.dto.RefundResponse;

@Service
public class RefundService {

	private final RefundRepository refundRepository;

	public RefundService(RefundRepository refundRepository) {
		this.refundRepository = refundRepository;
	}

	public List<RefundResponse> getAllRefunds() {
		return refundRepository.findAll().stream()
			.map(this::toResponse)
			.collect(Collectors.toList());
	}

	public List<RefundResponse> getRefundsForOrder(Long orderId) {
		return refundRepository.findByOrderId(orderId).stream()
			.map(this::toResponse)
			.collect(Collectors.toList());
	}

	private RefundResponse toResponse(Refund refund) {
		RefundResponse response = new RefundResponse();
		response.setId(refund.getId());
		response.setOrderId(refund.getOrder().getId());
		response.setOrderNumber(refund.getOrder().getOrderNumber());
		response.setPaymentTransactionId(refund.getPaymentTransactionId());
		response.setAmount(refund.getAmount());
		response.setCurrency(refund.getCurrency());
		response.setType(refund.getType().toString());
		response.setMethod(refund.getMethod().toString());
		response.setStatus(refund.getStatus().toString());
		response.setReason(refund.getReason());
		response.setCreatedBy(refund.getCreatedBy());
		response.setCreatedAt(refund.getCreatedAt());
		response.setUpdatedAt(refund.getUpdatedAt());
		return response;
	}
}
