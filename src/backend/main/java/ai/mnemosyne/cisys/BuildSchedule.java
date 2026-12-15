/*
 * Eclipse Public License - v 2.0
 *
 *   THE ACCOMPANYING PROGRAM IS PROVIDED UNDER THE TERMS OF THIS ECLIPSE
 *   PUBLIC LICENSE ("AGREEMENT"). ANY USE, REPRODUCTION OR DISTRIBUTION
 *   OF THE PROGRAM CONSTITUTES RECIPIENT'S ACCEPTANCE OF THIS AGREEMENT.
 */

package ai.mnemosyne.cisys;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.time.Instant;

/**
 * A cron schedule that builds the tip of one branch of a project. {@code nextRunAt} is the next
 * time it is due; it is always computed from the time it is advanced, so downtime never queues a
 * burst of missed runs.
 */
@Entity
public class BuildSchedule extends IdentifiedEntity {
  @Column(nullable = false)
  public Long projectId;

  @Column(nullable = false, length = 255)
  public String branch;

  @Column(nullable = false, length = 100)
  public String cron;

  @Column(nullable = false, length = 64)
  public String timeZone;

  @Column(nullable = false)
  public Instant nextRunAt;

  @Column(nullable = false)
  public boolean enabled = true;

  public Instant lastFiredAt;

  @Column(length = 255)
  public String createdBy;
}
