package com.cmsj.pet.kind;

import com.cmsj.pet.skill.SkillTree;

/**
 * A kind whose skills are all shared ones (see {@link com.cmsj.pet.skill.PetAbilities}): only its tree is its own.
 */
public record TreeKind(SkillTree tree) implements PetKind {
}
