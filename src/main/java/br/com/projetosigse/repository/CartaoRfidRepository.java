package br.com.projetosigse.repository;

import br.com.projetosigse.model.CartaoRfid;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartaoRfidRepository extends JpaRepository<CartaoRfid, Long> {

    Optional<CartaoRfid> findByUidIgnoreCase(String uid);

    List<CartaoRfid> findByAlunoId(Long alunoId);

    long countByAlunoId(Long alunoId);

    long countByAlunoIdAndAtivoTrue(Long alunoId);

    void deleteByAlunoId(Long alunoId);

    void deleteByResponsavelId(Long responsavelId);
}
