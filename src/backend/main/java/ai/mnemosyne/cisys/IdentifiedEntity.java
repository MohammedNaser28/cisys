/*
 * Eclipse Public License - v 2.0
 *
 *   THE ACCOMPANYING PROGRAM IS PROVIDED UNDER THE TERMS OF THIS ECLIPSE
 *   PUBLIC LICENSE ("AGREEMENT"). ANY USE, REPRODUCTION OR DISTRIBUTION
 *   OF THE PROGRAM CONSTITUTES RECIPIENT'S ACCEPTANCE OF THIS AGREEMENT.
 */

package ai.mnemosyne.cisys;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

/**
 * Base class for the entities whose primary key the database generates.
 *
 * <p>The key is an identity column, so an insert leaves the id out and PostgreSQL returns the value
 * it assigned; every such column is declared {@code GENERATED ALWAYS AS IDENTITY} in the schema.
 * This replaces {@code PanacheEntity}, whose default {@code AUTO} strategy makes Hibernate allocate
 * one sequence per table, and those sequences are gone. Entities whose key is not a generated
 * number keep their own {@code @Id}: {@link Settings} and {@link Branding} write their row with the
 * explicit id 1, which {@code GENERATED ALWAYS} rejects, and {@link AllowedImage} is keyed by name.
 *
 * <p>{@code equals}, {@code hashCode} and {@code toString} match {@code PanacheEntity}, so code and
 * tests that compare entities behave as before.
 */
@MappedSuperclass
public abstract class IdentifiedEntity extends PanacheEntityBase {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (other == null || getClass() != other.getClass()) {
      return false;
    }
    IdentifiedEntity entity = (IdentifiedEntity) other;
    return id != null && id.equals(entity.id);
  }

  @Override
  public int hashCode() {
    return id == null ? 0 : id.hashCode();
  }

  @Override
  public String toString() {
    return getClass().getSimpleName() + "<" + id + ">";
  }
}
