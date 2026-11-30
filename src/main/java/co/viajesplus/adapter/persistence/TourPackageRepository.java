package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.TourPackage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TourPackageRepository extends JpaRepository<TourPackage, Long> {

    List<TourPackage> findAllByOrderByPricePerPersonAsc();
}
