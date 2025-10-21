package co.personal.endyearinvoice.batch;


import co.personal.endyearinvoice.domain.Policy;
import jakarta.batch.api.chunk.AbstractItemReader;
import jakarta.batch.runtime.context.JobContext;
import jakarta.batch.runtime.context.StepContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

@Named("co.personal.endyearinvoice.batch.PolicyPagingReader")
public class PolicyPagingReader extends AbstractItemReader {

    @Inject
    JobContext jobContext;

    @Inject
    StepContext stepContext;
    @PersistenceContext
    EntityManager entityManager;


    private Iterator<Policy> buffer;
    private int page = 0;
    private int pageSize = 200;

    @Override
    public void open(Serializable checkpoint) throws Exception {
        String chunkSize = jobContext.getProperties()
                .getProperty("chunkSize");
        if (Objects.nonNull(chunkSize))
            pageSize = Integer.parseInt(chunkSize);
    }

    @Override
    public Object readItem() throws Exception {
        if (buffer == null || !buffer.hasNext()){
            List<Policy> next = fetchPage(page++,pageSize);
            if(Objects.isNull(next))
                return null;
            buffer = next.iterator();
        }
        return buffer.next();
    }

    private List<Policy> fetchPage(int i, int pageSize) {
        int year = Integer.parseInt(jobContext.getProperties().getProperty("year"));
        String bundesland = jobContext.getProperties().getProperty("bundesland");
        LocalDate day = LocalDate.of(year, 12, 31);
        String base = "SELECT p FROM Policy p WHERE p.validFrom <= :day AND p.validTo >= :day AND p.cancelled=false";
        if (bundesland != null && !bundesland.isBlank())
            base += "AND p.bundesland = :bl";

        var q = entityManager.createQuery(base, Policy.class)
                .setParameter("day", day)
                .setFirstResult(page * pageSize)
                .setMaxResults(pageSize);

        if (bundesland != null && !bundesland.isBlank())
            q.setParameter("bl", bundesland);

        return q.getResultList();
    }
}
