package kz.tms.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<DeliveryOrder, Long>, JpaSpecificationExecutor<DeliveryOrder> {

    @Query(value = "select nextval('order_number_seq')", nativeQuery = true)
    long nextNumber();

    @EntityGraph(attributePaths = {"client", "courier"})
    Optional<DeliveryOrder> findWithUsersById(Long id);

    @Override
    @EntityGraph(attributePaths = {"client", "courier"})
    Page<DeliveryOrder> findAll(Specification<DeliveryOrder> specification, Pageable pageable);

    Page<DeliveryOrder> findByClientIdAndNumberContainingIgnoreCase(Long clientId, String number, Pageable pageable);

    Optional<DeliveryOrder> findByTrackingKey(String trackingKey);

    List<DeliveryOrder> findByCourierIdAndStatusInAndDeliveryDateLessThanEqual(
            Long courierId, Collection<OrderStatus> statuses, LocalDate date);

    boolean existsByCourierIdAndStatusIn(Long courierId, Collection<OrderStatus> statuses);

    boolean existsByClientIdAndStatusIn(Long clientId, Collection<OrderStatus> statuses);

    @Query("""
            select new kz.tms.order.LoadRow(o.courier.id, o.deliveryDate, o.timeSlot, count(o))
            from DeliveryOrder o
            where o.status in :statuses and o.deliveryDate in :dates
            group by o.courier.id, o.deliveryDate, o.timeSlot
            """)
    List<LoadRow> countLoad(Collection<OrderStatus> statuses, Collection<LocalDate> dates);
}
