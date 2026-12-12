package com.cmsj.pet.kind;

import com.cmsj.pet.skill.SkillTree;
import com.cmsj.pet.skill.SkillTrees;

/**
 * A kind whose skills are all shared ones (see {@link com.cmsj.pet.skill.PetAbilities}): only its tree is its own.
 *
 * @param treeId id of the tree in the data packs, see {@link SkillTrees}
 */
public record TreeKind(String treeId) implements PetKind {
	@Override
	public SkillTree tree() {
		return SkillTrees.get(treeId);
	}
}
