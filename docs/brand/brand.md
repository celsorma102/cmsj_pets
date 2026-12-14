# Marca CMSJ

## Peças
| Arquivo | Uso |
|---|---|
| `cmsj-avatar.png` | avatar de autor (CurseForge, GitHub, Discord) |
| `cmsj-pets.png` | logo do mod CMSJ Pets |
| `cmsj-template.png` | base vazia para o próximo projeto |

## O que se repete em todo projeto
- Moldura escura arredondada
- Céu azul-noite com anéis
- Faixa de grama e terra
- Letreiro **CMSJ** embaixo, em branco, creme e amarelo com contorno escuro

O que muda é só o desenho do meio (moedas no de economia, pets no CMSJ Pets).

## Cores
| Cor | Hex |
|---|---|
| Moldura | `#0f1426` |
| Céu (borda → centro) | `#1a2744` `#24365e` `#2f4a78` |
| Grama | `#a4df55` `#7ac142` |
| Terra | `#7d5434` `#4a2f20` |
| Ouro | `#ffd84a` `#e39a17` |
| Verde de destaque | `#3ddc68` |
| Contorno do letreiro | `#26140a` |

## Regras
- Desenhe numa grade de 64x64 e amplie sem suavização (os PNGs saem em 1024x1024).
- Todo desenho do meio tem contorno escuro e fica acima da grama.

## Gerar de novo
```
python cmsj_brand.py
```

## Arte do Minecraft
O zumbi, o creeper e o esqueleto de `cmsj-pets.png` são montados com as texturas vanilla (da Mojang), lidas do cliente que o Gradle baixou.
Serve como arte da página de um mod; não faz parte da marca CMSJ em si e não pode ser registrado como marca.
