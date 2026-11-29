package ma.fpl.rdv.config;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.repository.ServiceTypeRepository;
import ma.fpl.rdv.repository.SlotRepository;

@Component
@Profile("local")
public class LocalDataSeeder implements ApplicationRunner {

	private static final String ZONE = "Africa/Casablanca";

	private final ServiceTypeRepository serviceRepository;
	private final SlotRepository slotRepository;
	private final Clock clock;

	public LocalDataSeeder(ServiceTypeRepository serviceRepository, SlotRepository slotRepository, Clock clock) {
		this.serviceRepository = serviceRepository;
		this.slotRepository = slotRepository;
		this.clock = clock;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
		seed("Service de scolarité", "Inscription et renseignements scolaires", tomorrow,
				List.of(LocalTime.of(9, 0), LocalTime.of(9, 30), LocalTime.of(10, 0)));
		seed("Service d'état civil", "Demandes d'actes d'état civil", tomorrow,
				List.of(LocalTime.of(11, 0), LocalTime.of(11, 30)));
	}

	private void seed(String name, String description, LocalDate day, List<LocalTime> starts) {
		if (serviceRepository.existsByName(name)) {
			return;
		}
		ServiceType service = serviceRepository.save(new ServiceType(name, description, ZONE));
		for (LocalTime start : starts) {
			slotRepository.save(new Slot(service, day, start, start.plusMinutes(30)));
		}
	}

}
